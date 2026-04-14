package com.melanin.service;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;
import com.melanin.common.BaseResponse;
import com.melanin.model.dto.UserDto;
import com.melanin.model.entity.User;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface UserService extends IService<User> {

    Long getCurrentUserId();

    User requireCurrentUser();

    Long findAnyDoctorUserId();

    void logout();

    String getCurrentUserRole();

    UserDto getCurrentUserInfo();

    void updateUserInfo(UserDto userDto);

    Page<UserDto> pageAllUsers(Integer page, Integer pageSize, String role);

    void updateUserStatus(Long id, Long status);

    Map<String, Object> getSystemStatistics();

    Boolean updatePassword(String userAccount, String newPassword);

    BaseResponse<Map<String, String>> upload(MultipartFile image);

    String setDirectory(String directory, String method);

    String getFile(MultipartFile file);

    String recongize(String savedFilePath);
}
