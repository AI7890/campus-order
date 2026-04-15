package com.xiaozhi.controller.user;

import com.xiaozhi.context.BaseContext;
import com.xiaozhi.entity.User;
import com.xiaozhi.exception.BaseException;
import com.xiaozhi.mapper.UserMapper;
import com.xiaozhi.result.Result;
import com.xiaozhi.service.ImageUploadService;
import java.io.IOException;
import java.util.*;
import javax.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/user/user/profile")
public class UserProfileController {

    private final UserMapper users;
    private final ImageUploadService images;

    public UserProfileController(UserMapper users, ImageUploadService images) {
        this.users = users;
        this.images = images;
    }

    @GetMapping
    public Result<Map<String, Object>> get() {
        return Result.success(publicProfile(current()));
    }

    @PostMapping
    public Result<Map<String, Object>> save(
        @RequestParam String name,
        @RequestParam(required = false) MultipartFile file,
        HttpServletRequest request
    ) throws IOException {
        User user = current();
        String nickname = name.trim();
        if (
            nickname.isEmpty() ||
            nickname.codePointCount(0, nickname.length()) > 32 ||
            nickname.chars().anyMatch(Character::isISOControl)
        ) throw new BaseException("昵称请输入1至32个字符");
        String avatar = user.getAvatar();
        if (file != null) avatar = images.upload(file, request).getData();
        if (users.updateProfile(user.getId(), nickname, avatar) != 1) throw new BaseException(
            "资料保存失败，请重试"
        );
        user.setName(nickname);
        user.setAvatar(avatar);
        return Result.success(publicProfile(user));
    }

    private User current() {
        Long id = BaseContext.getCurrentId();
        if (id == null) throw new BaseException("请先登录");
        User user = users.getById(id);
        if (user == null) throw new BaseException("账户不存在，请退出后重新登录");
        return user;
    }

    private Map<String, Object> publicProfile(User user) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("name", user.getName());
        data.put("avatar", user.getAvatar());
        return data;
    }
}
