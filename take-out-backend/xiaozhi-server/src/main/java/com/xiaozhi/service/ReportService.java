package com.xiaozhi.service;

import com.xiaozhi.vo.OrderReportVO;
import com.xiaozhi.vo.SalesTop10ReportVO;
import com.xiaozhi.vo.TurnoverReportVO;
import com.xiaozhi.vo.UserReportVO;
import java.time.LocalDate;
import javax.servlet.http.HttpServletResponse;

public interface ReportService {
    /**
     * 指定时间范围内的营业额统计
     *
     * @param begin 开始日期
     * @param end   结束日期
     * @return 营业额统计VO
     */
    TurnoverReportVO getTurnoverStatistics(LocalDate begin, LocalDate end);

    /**
     * 指定时间范围内的用户统计
     *
     * @param begin 开始日期
     * @param end   结束日期
     * @return 用户统计VO
     */
    UserReportVO getUserStatistics(LocalDate begin, LocalDate end);

    /**
     * 指定时间范围内的订单统计
     *
     * @param begin 开始日期
     * @param end   结束日期
     * @return 订单统计VO
     */
    OrderReportVO getOrderStatistics(LocalDate begin, LocalDate end);

    /**
     * 指定时间范围内的Top10销售商品统计
     *
     * @param begin 开始日期
     * @param end   结束日期
     * @return Top10销售商品统计VO
     */
    SalesTop10ReportVO getTop10Statistics(LocalDate begin, LocalDate end);

    /**
     * 导出报表数据
     *
     * @param response 响应对象
     */
    void exportBusinessData(HttpServletResponse response);
}
