package com.xiaozhi.service;

import com.xiaozhi.dto.UserLoginDTO;
import com.xiaozhi.entity.User;

public interface UserService {
    User wxLogin(UserLoginDTO userLoginDTO);
}
