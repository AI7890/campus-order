package com.xiaozhi.service.impl;

import com.github.pagehelper.Page;
import com.github.pagehelper.PageHelper;
import com.xiaozhi.constant.PasswordConstant;
import com.xiaozhi.constant.StatusConstant;
import com.xiaozhi.dto.EmployeeDTO;
import com.xiaozhi.dto.EmployeeLoginDTO;
import com.xiaozhi.dto.EmployeePageQueryDTO;
import com.xiaozhi.entity.Employee;
import com.xiaozhi.exception.PasswordErrorException;
import com.xiaozhi.mapper.EmployeeMapper;
import com.xiaozhi.result.PageResult;
import com.xiaozhi.service.EmployeeService;
import java.util.List;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class EmployeeServiceImpl implements EmployeeService {

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbc;

    @Autowired
    private com.xiaozhi.security.LoginSecurity loginSecurity;

    @Autowired
    private EmployeeMapper employeeMapper;

    /**
     * 员工登录
     *
     */
    public Employee login(EmployeeLoginDTO employeeLoginDTO) {
        String username = employeeLoginDTO.getUsername();
        String password = employeeLoginDTO.getPassword();

        if (
            username == null ||
            username.length() > 64 ||
            password == null ||
            password.length() > 128
        ) throw new PasswordErrorException("账号或密码不正确");
        loginSecurity.attempt("account:" + username.toLowerCase(java.util.Locale.ROOT), 10);
        Employee employee = employeeMapper.getByUsername(username);
        if (
            employee == null ||
            !com.xiaozhi.security.PasswordHash.matches(password, employee.getPassword()) ||
            employee.getStatus() == StatusConstant.DISABLE
        ) throw new PasswordErrorException("账号或密码不正确");
        if (!employee.getPassword().startsWith("pbkdf2$")) {
            String hash = com.xiaozhi.security.PasswordHash.hash(password);
            int changed = jdbc.update(
                "update employee set password=? where id=? and password=?",
                hash,
                employee.getId(),
                employee.getPassword()
            );
            if (changed != 1) throw new PasswordErrorException("账号状态变化，请重试");
            employee.setPassword(hash);
        }
        // 3、返回实体对象
        return employee;
    }

    // 新增员工
    @Override
    public void save(EmployeeDTO employeeDTO) {
        Employee employee = new Employee();
        // 对象属性拷贝  前端传来的->后端数据对象（用来存储到数据库）
        BeanUtils.copyProperties(employeeDTO, employee);
        // 设置默认状态
        employee.setStatus(StatusConstant.ENABLE);
        if (PasswordConstant.DEFAULT_PASSWORD == null || PasswordConstant.DEFAULT_PASSWORD.length() < 12) {
            throw new com.xiaozhi.exception.BaseException("请先配置员工初始密码，至少 12 位");
        }
        employee.setPassword(
            com.xiaozhi.security.PasswordHash.hash(PasswordConstant.DEFAULT_PASSWORD)
        );
        /* //设置创建时间和更新时间
        employee.setCreateTime(LocalDateTime.now());
        employee.setUpdateTime(LocalDateTime.now());

        // 设置当前创建人和修改人的id
        // 从threadlocal中获取当前登录的员工id
        employee.setCreateUser(BaseContext.getCurrentId());
        employee.setUpdateUser(BaseContext.getCurrentId());
*/
        employeeMapper.insert(employee);
    }

    // 分页查询员工
    @Override
    public PageResult pageQuery(EmployeePageQueryDTO employeePageQueryDTO) {
        // 1、根据分页查询条件查询数据库中的数据
        PageHelper.startPage(employeePageQueryDTO.getPage(), employeePageQueryDTO.getPageSize());
        Page<Employee> page = employeeMapper.pageQuery(employeePageQueryDTO);
        // 2、获取分页查询结果
        long total = page.getTotal();
        List<Employee> records = page.getResult();
        // 3、返回分页查询结果
        return new PageResult(total, records);
    }

    // 启用禁用员工账号
    @Override
    public void startOrStop(Integer status, long id) {
        Employee employee = Employee.builder().status(status).id(id).build();
        employeeMapper.update(employee);
    }

    // 根据id查询员工信息
    @Override
    public Employee getById(long id) {
        Employee employee = employeeMapper.selectByPrimaryKey(id);
        employee.setPassword("****");
        return employee;
    }

    // 更新员工信息
    @Override
    public void update(EmployeeDTO employeeDTO) {
        // DTO中没有密码，所以不更新密码字段
        Employee employee = new Employee();
        BeanUtils.copyProperties(employeeDTO, employee);
        /*employee.setUpdateTime(LocalDateTime.now());
        employee.setUpdateUser(BaseContext.getCurrentId());*/
        employeeMapper.update(employee);
    }
}
