package com.melanin.controller;

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.UserDto;
import com.melanin.model.entity.User;
import com.melanin.service.LoginService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
@RequestMapping("/user")
@Slf4j
public class LoginController {

    @Resource
    private LoginService loginService;

    @PostMapping("/login")
    public BaseResponse<UserDto> login(@RequestBody User user) {
        UserDto dto = loginService.login(user);
        return ResultUtils.success(dto);
    }

    @PostMapping("/register")
    public BaseResponse<Long> register(@RequestBody User user) {
        return ResultUtils.success(loginService.register(user));
    }

    @PostMapping("/logout")
    public BaseResponse<String> logout() {
        loginService.logout();
        return ResultUtils.success("登出成功");
    }
}
