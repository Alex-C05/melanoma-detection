package com.melanin.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.mapper.UserMapper;
import com.melanin.model.dto.LoginUser;
import com.melanin.model.entity.User;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;


/**
 * SpringSecurity登录认证
 * @author Atanycosts
 */
@Service
public class UserDetailsServiceImpl implements UserDetailsService {

    @Autowired
    private UserMapper userMapper;

    @Override
    public UserDetails loadUserByUsername(String userAccount) throws UsernameNotFoundException {

        // 根据用户名查询用户信息
        LambdaQueryWrapper<User> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(User::getUserAccount, userAccount);
        User user = userMapper.selectOne(wrapper);
        // 如果查询不到数据就通过抛出异常来给出提示
        if (Objects.isNull(user)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户不存在或密码错误");
        }

        // TODO 根据用户查询权限信息 添加到LoginUser中
        // 写死的操作
        // List<String> list = new ArrayList<>(Arrays.asList("test","admin"));

        List<String> list = new ArrayList<>(Arrays.asList(user.getUserRole()));
        // 封装成UserDetails对象返回
        return new LoginUser(user, list);
    }
}