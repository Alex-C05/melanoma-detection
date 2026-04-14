package com.melanin.service;

import com.melanin.model.dto.LoginUser;
import com.melanin.model.dto.UserDto;
import com.melanin.model.entity.User;

public interface LoginService {

    UserDto getSafetyUser(LoginUser loginUser);

    UserDto login(User user);

    void logout();

    Long register(User user);
}
