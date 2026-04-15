package com.xiaozhi.aspect;

import com.xiaozhi.annotation.AutoFill;
import com.xiaozhi.constant.AutoFillConstant;
import com.xiaozhi.context.BaseContext;
import com.xiaozhi.enumeration.OperationType;
import java.lang.reflect.Method;
import java.time.LocalDateTime;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.stereotype.Component;

/*
   自定义切面，用于自动填充字段
 */
@Aspect
@Component
@Slf4j
public class AutoFillAspect {

    /*
     * 切入点
     */
    @Pointcut(
        "execution(* com.xiaozhi.mapper.*.*(..)) && @annotation(com.xiaozhi.annotation.AutoFill)"
    )
    public void autoFillPointcut() {}

    /*
     * 前置通知
     */
    @Before("autoFillPointcut()")
    public void autoFill(JoinPoint joinPoint) {
        log.info("开始自动填充……");
        // 获取当前被拦截的方法签名
        MethodSignature signature = (MethodSignature) joinPoint.getSignature(); //方法签名对象
        AutoFill autoFill = signature.getMethod().getAnnotation(AutoFill.class); //获取方法上的注解对象
        OperationType operationType = autoFill.value(); //获取数据库操作类型
        // 获取到当前被拦截的方法的参数--实体对象
        Object[] args = joinPoint.getArgs();
        // 判断参数是否为空
        if (args == null || args.length == 0) {
            return;
        }
        Object entity = args[0];
        // 准备赋值的数据
        LocalDateTime now = LocalDateTime.now();
        long currentUserId = BaseContext.getCurrentId();
        // 根据当前的操作类型，为对应的属性通过反射赋值数据
        if (operationType == OperationType.INSERT) {
            // 如果是新增操作，自动填充创建人和创建时间
            try {
                Method setCreateTime = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_CREATE_TIME, LocalDateTime.class);
                Method setCreateUser = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_CREATE_USER, Long.class);
                Method setUpdateTime = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_UPDATE_TIME, LocalDateTime.class);
                Method setUpdateUser = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_UPDATE_USER, Long.class);

                setCreateTime.invoke(entity, now);
                setCreateUser.invoke(entity, currentUserId);
                setUpdateTime.invoke(entity, now);
                setUpdateUser.invoke(entity, currentUserId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        } else if (operationType == OperationType.UPDATE) {
            // 如果是更新操作，自动填充更新人和更新时间
            try {
                Method setUpdateTime = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_UPDATE_TIME, LocalDateTime.class);
                Method setUpdateUser = entity
                    .getClass()
                    .getDeclaredMethod(AutoFillConstant.SET_UPDATE_USER, Long.class);

                setUpdateTime.invoke(entity, now);
                setUpdateUser.invoke(entity, currentUserId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}
