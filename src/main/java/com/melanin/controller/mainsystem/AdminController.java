package com.melanin.controller.mainsystem;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.model.dto.UserDto;
import com.melanin.service.UserService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
@RequestMapping("/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Resource
    private UserService userService;

    /**
     * 管理员查询所有用户
     */
    @GetMapping("/user/list")
    public BaseResponse<Page<UserDto>> getAllUsers(
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer pageSize,
            @RequestParam(required = false) String role) {

        Page<UserDto> pageInfo = userService.pageAllUsers(page, pageSize, role);
        return ResultUtils.success(pageInfo);
    }

    /**
     * 管理员修改用户状态
     */
    @PutMapping("/user/{id}/status")
    public BaseResponse<String> updateUserStatus(
            @PathVariable Long id,
            @RequestParam Long status) {

        userService.updateUserStatus(id, status);
        return ResultUtils.success("修改成功");
    }

    /**
     * 系统统计
     */
    @GetMapping("/statistics")
    public BaseResponse<Object> getStatistics() {
        return ResultUtils.success(userService.getSystemStatistics());
    }
}