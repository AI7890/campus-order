package com.xiaozhi.service.impl;

import com.xiaozhi.dto.GoodsSalesDTO;
import com.xiaozhi.entity.Orders;
import com.xiaozhi.mapper.OrderDetailMapper;
import com.xiaozhi.mapper.OrdersMapper;
import com.xiaozhi.mapper.UserMapper;
import com.xiaozhi.service.ReportService;
import com.xiaozhi.service.WorkspaceService;
import com.xiaozhi.vo.*;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletOutputStream;
import javax.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.apache.poi.xssf.usermodel.XSSFRow;
import org.apache.poi.xssf.usermodel.XSSFSheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class ReportServiceImpl implements ReportService {

    @Autowired
    private OrdersMapper ordersMapper;

    @Autowired
    private UserMapper userMapper;

    @Autowired
    private OrderDetailMapper orderDetailMapper;

    @Autowired
    private WorkspaceService workspaceService;

    @Override
    public TurnoverReportVO getTurnoverStatistics(LocalDate begin, LocalDate end) {
        // 生成begin到end之间的日期列表
        List<LocalDate> dateList = getDateList(begin, end);
        // 存放对应天数的总营业额
        List<Double> turnoverList = new ArrayList<>();
        for (LocalDate date : dateList) {
            // 获取当天的开始时间和结束时间
            LocalDateTime startTime = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime endTime = LocalDateTime.of(date, LocalTime.MAX);
            // 根据时间范围查询订单表，获取订单状态为已完成的订单
            Map map = new HashMap<>();
            map.put("startTime", startTime);
            map.put("endTime", endTime);
            map.put("status", Orders.COMPLETED);
            Double turnover = ordersMapper.sumByMap(map);
            turnoverList.add(turnover == null ? 0.0 : turnover);
        }
        return TurnoverReportVO.builder()
            .dateList(StringUtils.join(dateList, ","))
            .turnoverList(StringUtils.join(turnoverList, ","))
            .build();
    }

    @Override
    public UserReportVO getUserStatistics(LocalDate begin, LocalDate end) {
        // 存放对应天数
        List<LocalDate> dateList = getDateList(begin, end);
        // 存放对应天数的用户总量
        List<Long> totalUserList = new ArrayList<>();
        // 存放对应天数的新增用户
        List<Long> newUserList = new ArrayList<>();

        // 用于记录从第一个人使用至startTime的用户数量
        Long toBeginTotalUser = userMapper.userCountByTheTime(
            LocalDateTime.of(begin, LocalTime.MIN)
        );
        for (LocalDate date : dateList) {
            // 获取当天的开始时间和结束时间
            LocalDateTime startTime = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime endTime = LocalDateTime.of(date, LocalTime.MAX);
            // 根据时间范围查询用户表，获取新增用户数量
            Map map = new HashMap<>();
            map.put("endTime", endTime);
            map.put("startTime", startTime);
            Long newUser = userMapper.countByMap(map);
            newUserList.add(newUser == null ? 0L : newUser);
            totalUserList.add((toBeginTotalUser += newUser));
        }
        return UserReportVO.builder()
            .dateList(StringUtils.join(dateList, ","))
            .totalUserList(StringUtils.join(totalUserList, ","))
            .newUserList(StringUtils.join(newUserList, ","))
            .build();
    }

    @Override
    public OrderReportVO getOrderStatistics(LocalDate begin, LocalDate end) {
        // 存放对应天数的集合
        List<LocalDate> dateList = getDateList(begin, end);
        List<Integer> orderCountList = new ArrayList<>();
        List<Integer> validOrderCountList = new ArrayList<>();
        Integer totalOrderCount = 0;
        Integer validOrderCount = 0;

        for (LocalDate date : dateList) {
            // 获取当天的开始时间和结束时间
            LocalDateTime startTime = LocalDateTime.of(date, LocalTime.MIN);
            LocalDateTime endTime = LocalDateTime.of(date, LocalTime.MAX);
            // 根据时间范围查询订单表，获取订单状态为已完成的订单
            Map map = new HashMap<>();
            map.put("startTime", startTime);
            map.put("endTime", endTime);
            Integer orderCount_day = ordersMapper.countOrderByMap(map);
            // 记录当天总订单数量
            orderCountList.add(orderCount_day == null ? 0 : orderCount_day);
            map.put("status", Orders.COMPLETED);
            // 记录当天已完成订单数量
            Integer validOrderCount_day = ordersMapper.countOrderByMap(map);
            validOrderCountList.add(validOrderCount_day == null ? 0 : validOrderCount_day);
            // 记录总订单数量
            totalOrderCount += orderCount_day;
            // 记录总已完成订单数量
            validOrderCount += validOrderCount_day;
        }
        Double orderCompletionRate = 0.0;
        if (totalOrderCount != 0) orderCompletionRate =
            validOrderCount.doubleValue() / totalOrderCount.doubleValue();

        return OrderReportVO.builder()
            .dateList(StringUtils.join(dateList, ","))
            .orderCountList(StringUtils.join(orderCountList, ","))
            .validOrderCountList(StringUtils.join(validOrderCountList, ","))
            .totalOrderCount(totalOrderCount)
            .validOrderCount(validOrderCount)
            .orderCompletionRate(orderCompletionRate)
            .build();
    }

    // Top10销售商品统计
    @Override
    public SalesTop10ReportVO getTop10Statistics(LocalDate begin, LocalDate end) {
        LocalDateTime startTime = LocalDateTime.of(begin, LocalTime.MIN);
        LocalDateTime endTime = LocalDateTime.of(end, LocalTime.MAX);
        List<GoodsSalesDTO> top10List = orderDetailMapper.listTop10ByTime(startTime, endTime);
        List<String> nameList = new ArrayList<>();
        List<String> numberList = new ArrayList<>();
        for (GoodsSalesDTO goodsSalesDTO : top10List) {
            nameList.add(goodsSalesDTO.getName());
            numberList.add(goodsSalesDTO.getNumber().toString());
        }
        return SalesTop10ReportVO.builder()
            .nameList(StringUtils.join(nameList, ","))
            .numberList(StringUtils.join(numberList, ","))
            .build();
    }

    /**
     * 导出报表数据
     *
     * @param response 响应对象
     */
    @Override
    public void exportBusinessData(HttpServletResponse response) {
        LocalDate now = LocalDate.now();
        LocalDate dayBegin = now.minusDays(30);
        LocalDate dateEnd = now.minusDays(1);

        // 获得30天内的开始时间和结束时间
        LocalDateTime begin = LocalDateTime.of(dayBegin, LocalTime.MIN);
        LocalDateTime end = LocalDateTime.of(dateEnd, LocalTime.MAX);
        // 根据时间范围查询概览对象
        BusinessDataVO businessDataVO = workspaceService.getBusinessData(begin, end);

        // 通过POI将数据写入到ExceL文件中
        InputStream in = this.getClass()
            .getClassLoader()
            .getResourceAsStream("template/运营数据报表模板.xlsx");

        try {
            // 基于模板文件创建一个新的Excel文件
            XSSFWorkbook excel = new XSSFWorkbook(in);
            // 获取表格文件的sheet页
            XSSFSheet sheet = excel.getSheetAt(0);
            // 填充时间
            sheet
                .getRow(1)
                .getCell(1)
                .setCellValue("时间：" + dayBegin + "至" + dateEnd);
            // 填充概览数据
            XSSFRow row = sheet.getRow(3); //获取第4行
            row.getCell(2).setCellValue(businessDataVO.getTurnover()); //营业额
            row.getCell(4).setCellValue(businessDataVO.getOrderCompletionRate()); //订单完成率
            row.getCell(6).setCellValue(businessDataVO.getNewUsers()); //新增用户

            row = sheet.getRow(4); //获取第5行
            row.getCell(2).setCellValue(businessDataVO.getOrderCompletionRate()); //订单完成率
            row.getCell(4).setCellValue(businessDataVO.getUnitPrice()); //平均客单价

            LocalDate currentDate = dayBegin;
            // 填充明细数据
            for (int i = 0; i < 30; i++) {
                LocalDateTime todayBegin = LocalDateTime.of(currentDate, LocalTime.MIN);
                LocalDateTime todayEnd = LocalDateTime.of(currentDate, LocalTime.MAX);
                businessDataVO = workspaceService.getBusinessData(todayBegin, todayEnd);
                row = sheet.getRow(i + 7);
                row.getCell(1).setCellValue(currentDate.toString()); //日期
                row.getCell(2).setCellValue(businessDataVO.getTurnover()); //营业额
                row.getCell(3).setCellValue(businessDataVO.getValidOrderCount()); //有效订单数
                row.getCell(4).setCellValue(businessDataVO.getOrderCompletionRate()); //订单完成率
                row.getCell(5).setCellValue(businessDataVO.getUnitPrice()); //平均客单价
                row.getCell(6).setCellValue(businessDataVO.getNewUsers()); //新增用户数
                currentDate = currentDate.plusDays(1);
            }

            // 通过输出流将Excel文件下载到客户端浏览器
            ServletOutputStream outputStream = response.getOutputStream();
            excel.write(outputStream);

            // 关闭流
            outputStream.close();
            excel.close();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    // 生成begin到end之间的日期列表
    private List<LocalDate> getDateList(LocalDate begin, LocalDate end) {
        List<LocalDate> dateList = new ArrayList<>();
        LocalDate currentDate = begin;
        while (!currentDate.isAfter(end)) {
            dateList.add(currentDate);
            currentDate = currentDate.plusDays(1);
        }
        return dateList;
    }
}
