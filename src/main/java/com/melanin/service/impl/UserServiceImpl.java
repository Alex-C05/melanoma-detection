package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.melanin.common.BaseResponse;
import com.melanin.common.ResultUtils;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.UserMapper;
import com.melanin.model.dto.UserDto;
import com.melanin.model.dto.MelanomaResultDto;
import com.melanin.model.entity.User;
import com.melanin.service.MelanomaInferenceService;
import com.melanin.service.UserService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.Resource;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements UserService {

    @Resource
    private PasswordEncoder passwordEncoder;

    @Resource
    private MelanomaInferenceService melanomaInferenceService;

    @Value("${app.upload-dir:uploads}")
    private String uploadDir;

    private volatile String externalWorkDir;

    @Override
    public Long getCurrentUserId() {
        return requireCurrentUser().getId();
    }

    @Override
    public User requireCurrentUser() {
        String name = SecurityContextHolder.getContext().getAuthentication().getName();
        if (StringUtils.isBlank(name)) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        }
        User user = null;
        if (StringUtils.isNumeric(name)) {
            user = this.getById(Long.parseLong(name));
        }
        if (user == null) {
            LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
            wrapper.eq(User::getUserAccount, name);
            user = this.getOne(wrapper);
        }
        if (user == null) {
            throw new BusinessException(ErrorCode.NOT_LOGIN_ERROR, "用户未登录");
        }
        if (user.getUserStatus() != null && user.getUserStatus() == 0L) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "账号已被禁用");
        }
        return user;
    }

    @Override
    public Long findAnyDoctorUserId() {
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();
        w.eq(User::getUserRole, "ROLE_DOCTOR").last("LIMIT 1");
        User u = getOne(w);
        return u == null ? null : u.getId();
    }

    @Override
    public void logout() {
        SecurityContextHolder.clearContext();
        log.info("用户登出成功");
    }

    @Override
    public String getCurrentUserRole() {
        return requireCurrentUser().getUserRole();
    }

    @Override
    public UserDto getCurrentUserInfo() {
        User currentUser = requireCurrentUser();
        UserDto dto = new UserDto();
        BeanUtils.copyProperties(currentUser, dto);
        return dto;
    }

    @Override
    public void updateUserInfo(UserDto userDto) {
        User currentUser = requireCurrentUser();
        currentUser.setUserName(userDto.getUserName());
        currentUser.setUserPhone(userDto.getUserPhone());
        currentUser.setUserAvatar(userDto.getUserAvatar());
        this.updateById(currentUser);
    }

    @Override
    public Page<UserDto> pageAllUsers(Integer page, Integer pageSize, String role) {
        Page<User> pageParam = new Page<>(page, pageSize);
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.isNotBlank(role)) {
            String r = role;
            if ("USER".equalsIgnoreCase(r)) {
                r = "ROLE_USER";
            } else if ("DOCTOR".equalsIgnoreCase(r)) {
                r = "ROLE_DOCTOR";
            } else if ("ADMIN".equalsIgnoreCase(r)) {
                r = "ROLE_ADMIN";
            }
            wrapper.eq(User::getUserRole, r);
        }
        wrapper.orderByDesc(User::getUpdateTime);
        Page<User> userPage = this.page(pageParam, wrapper);
        Page<UserDto> dtoPage = new Page<>(userPage.getCurrent(), userPage.getSize(), userPage.getTotal());
        List<UserDto> list = new ArrayList<>();
        for (User user : userPage.getRecords()) {
            UserDto dto = new UserDto();
            BeanUtils.copyProperties(user, dto);
            list.add(dto);
        }
        dtoPage.setRecords(list);
        return dtoPage;
    }

    @Override
    public void updateUserStatus(Long id, Long status) {
        User user = this.getById(id);
        if (user == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "用户不存在");
        }
        user.setUserStatus(status);
        this.updateById(user);
    }

    @Override
    public Map<String, Object> getSystemStatistics() {
        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUser", this.count());
        LambdaQueryWrapper<User> patientWrapper = new LambdaQueryWrapper<>();
        patientWrapper.eq(User::getUserRole, "ROLE_USER");
        stats.put("patientCount", this.count(patientWrapper));
        LambdaQueryWrapper<User> doctorWrapper = new LambdaQueryWrapper<>();
        doctorWrapper.eq(User::getUserRole, "ROLE_DOCTOR");
        stats.put("doctorCount", this.count(doctorWrapper));
        return stats;
    }

    @Override
    public Boolean updatePassword(String userAccount, String newPassword) {
        if (!StringUtils.isNotBlank(userAccount) || !StringUtils.isNotBlank(newPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号或新密码不能为空");
        }
        LambdaQueryWrapper<User> w = new LambdaQueryWrapper<>();
        w.eq(User::getUserAccount, userAccount);
        User user = getOne(w);
        if (user == null) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "用户不存在");
        }
        user.setUserPassword(passwordEncoder.encode(newPassword));
        return updateById(user);
    }

    @Override
    public BaseResponse<Map<String, String>> upload(MultipartFile image) {
        if (image == null || image.isEmpty()) {
            return ResultUtils.error(ErrorCode.PARAMS_ERROR, "文件为空");
        }
        try {
            String url = saveMultipartReturnPublicUrl(image);
            Map<String, String> data = new HashMap<>();
            data.put("url", url);
            return ResultUtils.success(data);
        } catch (IOException e) {
            log.error("upload", e);
            return ResultUtils.error(ErrorCode.SYSTEM_ERROR, "上传失败");
        }
    }

    @Override
    public String setDirectory(String directory, String method) {
        this.externalWorkDir = directory;
        return "目录已更新: " + directory + " / " + method;
    }

    @Override
    public String getFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return "上传失败";
        }
        try {
            Path dir = resolveUploadPath();
            Files.createDirectories(dir);
            String name = UUID.randomUUID() + "_" + file.getOriginalFilename();
            Path target = dir.resolve(name);
            file.transferTo(target.toFile());
            return target.toAbsolutePath().toString();
        } catch (IOException e) {
            log.error("getFile", e);
            return "上传失败";
        }
    }

    @Override
    public String recongize(String savedFilePath) {
        if (savedFilePath == null || "上传失败".equals(savedFilePath)) {
            return "无法识别：文件无效";
        }
        MelanomaResultDto aiResult = melanomaInferenceService.analyzeImage(savedFilePath);
        return aiResult.getClassNameCn() + " (Confidence: " + String.format("%.2f", aiResult.getConfidence() * 100) + "%)";
    }

    private String saveMultipartReturnPublicUrl(MultipartFile file) throws IOException {
        Path dir = resolveUploadPath();
        Files.createDirectories(dir);
        String name = UUID.randomUUID() + "_" + StringUtils.defaultString(file.getOriginalFilename(), "image.jpg");
        Path target = dir.resolve(name);
        file.transferTo(target.toFile());
        return "/uploads/" + name;
    }

    private Path resolveUploadPath() {
        String base = externalWorkDir != null ? externalWorkDir : uploadDir;
        return Paths.get(base).toAbsolutePath().normalize();
    }

}
