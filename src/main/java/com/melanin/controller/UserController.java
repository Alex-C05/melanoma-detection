package com.melanin.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.model.dto.PasswordUpdateRequest;
import com.melanin.model.entity.User;
import com.melanin.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Paths;
import java.util.List;
import java.util.Map;

/**
 * 用户
 * @author Atanycosts
 * @date 2024/4/9
 */
@RestController
@RequestMapping("/user")
@Slf4j
public class UserController {

    @Autowired
    private UserService userService;

    /**
     * 用户信息分页查询, 需要admin权限
     *
     * @param page
     * @param pageSize
     * @param name
     * @return
     */
    @GetMapping("/page")
    @PreAuthorize("hasRole('ADMIN')") // 用户权限
    public BaseResponse<Page> page(int page, int pageSize, String name) {
        log.info("page = {},pageSize = {},name = {}", page, pageSize, name);

        //构造分页构造器
        Page pageInfo = new Page(page, pageSize);

        //构造条件构造器
        LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
        //添加过滤条件
        queryWrapper.like(StringUtils.isNotEmpty(name), User::getUserName, name);
        //添加排序条件
        queryWrapper.orderByDesc(User::getUpdateTime);

        //执行查询
        userService.page(pageInfo, queryWrapper);

        return ResultUtils.success(pageInfo);
    }

    /**
     * 根据ID修改用户信息
     *
     * @param user
     * @return
     */
    @PatchMapping
    @Transactional
    public BaseResponse<String> update(@RequestBody User user) {
        log.info("根据id修改用户信息..." + user.toString());

        // 不能修改密码
        userService.updateById(user);

        return ResultUtils.success("用户信息修改成功");
    }

    /**
     * 根据ID查询用户信息
     *
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public BaseResponse<User> getById(@PathVariable Long id) {
        log.info("根据id查询用户信息...");
        User user = userService.getById(id);
        // TODO 什么垃圾
        if (user != null) {
            user.setUserPassword("******");
            // 返回200
            return ResultUtils.success(user);
        }
        // 请求数据不存在
        return ResultUtils.error(ErrorCode.NOT_FOUND_ERROR);
    }

    /**
     * 修改密码,直接输入新密码
     * @param userAccount
     * @param userPassword
     * @return
     */
    @PatchMapping("/update")
    public BaseResponse<String> updatePassword(@RequestBody PasswordUpdateRequest req) {

        Boolean b = userService.updatePassword(req.getUserAccount(), req.getNewPassword());
        if (!b) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "修改失败");
        }
        return ResultUtils.success("修改成功");
    }

    /**
     * 测试
     *
     * @return
     */
    @GetMapping("/test")
    public String test() {
        return "测试";
    }


    /**
     * 上传图片
     *
     * @param image
     * @return
     */
    @PostMapping("/upload")
    @ResponseBody
    public BaseResponse<Map<String, String>> upload(@RequestParam("image") MultipartFile image) {

        log.info("image{}", image.toString());

        return userService.upload(image);
    }

    /**
     * 上传图片并直接返回公网 URL 字符串（供前端直接使用）
     */
    @PostMapping("/upload-string")
    @ResponseBody
    public BaseResponse<String> uploadString(@RequestParam("image") MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return ResultUtils.error(400, "文件为空");
        }
        try {
            String savedPath = userService.getFile(image);
            if ("上传失败".equals(savedPath)) {
                return ResultUtils.error(500, "上传失败");
            }
            // Windows 下 savedPath 为反斜杠路径，不能用 lastIndexOf('/')；统一用 Path 取文件名
            String fileName = Paths.get(savedPath).getFileName().toString();
            String publicUrl = "/uploads/" + fileName;
            return ResultUtils.success(publicUrl);
        } catch (Exception e) {
            log.error("uploadString", e);
            return ResultUtils.error(500, "上传失败");
        }
    }

    /**
     * 改目录和方法名
     * @param directory
     * @param method
     * @return
     */
    @GetMapping("/directory")
    public BaseResponse setDirectory(String directory,String method) {
        String s = userService.setDirectory(directory, method);
        return ResultUtils.success(s);
    }

    /**
     * 上传并识别
     * @param file
     * @return
     */
    @PostMapping("/upload-image")
    public String handleFileUpload(@RequestParam("image") MultipartFile file) {
        String s = userService.getFile(file);

        if ("上传失败".equals(s)){
            return "上传失败";
        }
        return userService.recongize(s);
    }
}
