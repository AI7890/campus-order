package com.xiaozhi.controller.admin;

import com.xiaozhi.constant.JwtClaimsConstant;
import com.xiaozhi.dto.EmployeeDTO;
import com.xiaozhi.dto.EmployeeLoginDTO;
import com.xiaozhi.dto.EmployeePageQueryDTO;
import com.xiaozhi.entity.Employee;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.EmployeeService;
import com.xiaozhi.utils.JwtUtil;
import com.xiaozhi.vo.EmployeeLoginVO;
import io.swagger.annotations.ApiOperation;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

/**
 * 员工管理
     */
@RestController
@RequestMapping("/admin/employee")
@Slf4j
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;

    @Autowired
    private JwtProperties jwtProperties;

    /**
     * 登录
     *
     */
    @Autowired
    private com.xiaozhi.security.LoginSecurity loginSecurity;

    @PostMapping("/login")
    public Result<EmployeeLoginVO> login(
        @RequestBody EmployeeLoginDTO employeeLoginDTO,
        javax.servlet.http.HttpServletRequest request
    ) {
        log.debug("收到管理端登录请求");

        loginSecurity.attempt("ip:" + request.getRemoteAddr(), 40);
        Employee employee = employeeService.login(employeeLoginDTO);

        // 登录成功后，生成jwt令牌
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.EMP_ID, employee.getId());
        claims.put("pwdv", com.xiaozhi.security.PasswordHash.stamp(employee.getPassword()));
        String token = JwtUtil.createJWT(
            jwtProperties.getAdminSecretKey(),
            jwtProperties.getAdminTtl(),
            claims
        );

        EmployeeLoginVO employeeLoginVO = EmployeeLoginVO.builder()
            .role(employee.getRole())
            .shopId(employee.getShopId())
            .id(employee.getId())
            .userName(employee.getUsername())
            .name(employee.getName())
            .token(token)
            .build();

        return Result.success(employeeLoginVO);
    }

    /**
     * 退出
     *
     */
    @PostMapping("/logout")
    public Result<String> logout(javax.servlet.http.HttpServletRequest request) {
        String token = request.getHeader(jwtProperties.getAdminTokenName());
        loginSecurity.revoke(token, JwtUtil.parseJWT(jwtProperties.getAdminSecretKey(), token));
        return Result.success();
    }

    // 新增员工
    @PostMapping
    @ApiOperation("新增员工")
    public Result save(@RequestBody EmployeeDTO employeeDTO) {
        log.info("新增员工请求");
        return Result.error("请在店铺管理中创建绑定店铺的商户账号");
    }

    // 查询员工列表
    @GetMapping("/page")
    @ApiOperation("查询员工列表")
    public Result<PageResult> pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        PageResult pageResult = employeeService.pageQuery(employeePageQueryDTO);
        return Result.success(pageResult);
    }

    // 启用禁用员工账号
    @PostMapping("/status/{status}")
    @ApiOperation("启用禁用员工账号")
    public Result startOrStop(@PathVariable Integer status, long id) {
        log.info("启用禁用员工账号：{}", status);
        employeeService.startOrStop(status, id);
        return Result.success();
    }

    // 获取员工信息
    @GetMapping("/{id}")
    @ApiOperation("获取员工信息")
    public Result<Employee> getById(@PathVariable long id) {
        Employee employee = employeeService.getById(id);
        return Result.success(employee);
    }

    // 更新员工信息
    @PutMapping
    @ApiOperation("更新员工信息")
    public Result update(@RequestBody EmployeeDTO employeeDTO) {
        log.info("更新员工信息请求");
        employeeService.update(employeeDTO);
        return Result.success();
    }
}
