package com.xiaozhi.controller.user;

import com.xiaozhi.constant.JwtClaimsConstant;
import com.xiaozhi.dto.UserLoginDTO;
import com.xiaozhi.entity.User;
import com.xiaozhi.properties.JwtProperties;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.UserService;
import com.xiaozhi.utils.JwtUtil;
import com.xiaozhi.vo.UserLoginVO;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import java.util.HashMap;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/user/user")
@Slf4j
@Api(tags = "C端用户相关接口")
public class UserController {

    @Autowired
    private UserService userService;

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private com.xiaozhi.security.LoginSecurity loginSecurity;

    @PostMapping("/logout")
    public Result<Void> logout(javax.servlet.http.HttpServletRequest request) {
        String token = request.getHeader(jwtProperties.getUserTokenName());
        loginSecurity.revoke(token, JwtUtil.parseJWT(jwtProperties.getUserSecretKey(), token));
        return Result.success();
    }

    @ApiOperation("微信登录")
    @PostMapping("/login")
    public Result<UserLoginVO> login(
        @RequestBody UserLoginDTO userLoginDTO,
        javax.servlet.http.HttpServletRequest request
    ) {
        log.debug("收到微信登录请求");
        loginSecurity.attempt("wx-ip:" + request.getRemoteAddr(), 60);
        if (
            userLoginDTO.getCode() == null ||
            userLoginDTO.getCode().length() > 256 ||
            userLoginDTO.getCode().trim().isEmpty()
        ) throw new com.xiaozhi.exception.LoginFailedException("微信登录凭证无效");
        User user = userService.wxLogin(userLoginDTO);
        Map<String, Object> claims = new HashMap<>();
        claims.put(JwtClaimsConstant.USER_ID, user.getId());
        String token = JwtUtil.createJWT(
            jwtProperties.getUserSecretKey(),
            jwtProperties.getUserTtl(),
            claims
        );
        UserLoginVO userLoginVO = UserLoginVO.builder()
            .id(user.getId())
            .openid(user.getOpenid())
            .token(token)
            .build();
        return Result.success(userLoginVO);
    }
}
