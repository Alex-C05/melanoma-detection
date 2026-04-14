package com.melanin.controller.mainsystem;

import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.UserDto;
import com.melanin.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

/**
 * 用户信息/角色接口
 */
@RestController
@RequestMapping("/user")
@Slf4j
public class UserInfoController {

    @Resource
    private UserService userService;

    /**
     * 获取当前登录用户信息
     */
    @GetMapping("/info")
    @Operation(summary = "获取当前用户信息")
    public BaseResponse<UserDto> getCurrentUserInfo() {
        UserDto dto = userService.getCurrentUserInfo();
        return ResultUtils.success(dto);
    }

    /**
     * 获取当前用户角色
     */
    @GetMapping("/role")
    @Operation(summary = "获取用户角色")
    public BaseResponse<String> getUserRole() {
        String role = userService.getCurrentUserRole();
        return ResultUtils.success(role);
    }

    /**
     * 修改个人信息
     */
    @PutMapping("/info")
    @Operation(summary = "修改个人信息")
    public BaseResponse<String> updateUserInfo(@RequestBody UserDto userDto) {
        userService.updateUserInfo(userDto);
        return ResultUtils.success("修改成功");
    }
}