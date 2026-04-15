package com.xiaozhi.service;

import com.xiaozhi.dto.EmployeeDTO;
import com.xiaozhi.dto.EmployeeLoginDTO;
import com.xiaozhi.dto.EmployeePageQueryDTO;
import com.xiaozhi.entity.Employee;
import com.xiaozhi.result.PageResult;

public interface EmployeeService {
    /**
     * 员工登录
     */
    Employee login(EmployeeLoginDTO employeeLoginDTO);

    // 新增员工
    void save(EmployeeDTO employeeDTO);

    // 分页查询员工
    PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO);

    // 启用禁用员工账号
    void startOrStop(Integer status, long id);

    // 根据id查询员工信息
    Employee getById(long id);

    // 更新员工信息
    void update(EmployeeDTO employeeDTO);
}
