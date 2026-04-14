package com.melanin.service.impl;


import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import com.melanin.model.dto.LoginUser;
import com.melanin.model.dto.UserDto;
import com.melanin.model.entity.User;
import com.melanin.service.LoginService;
import com.melanin.service.UserService;
import com.melanin.utils.JwtUtil;
import com.melanin.utils.RedisCache;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 *
 * @author Atanycosts
 * @date 2024/4/9
 */
@Slf4j
@Service
public class LoginServiceImpl implements LoginService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private UserService userService;

    /**
     * 注册的时候用 ,加密
     */
    @Autowired
    private PasswordEncoder passwordEncoder;

    ///**
    // * webaseUtils
    // */
    //@Autowired
    //private WeBASEUtils weBASEUtils;

    /**
     * 用户脱敏
     *
     * @param loginUser
     * @return
     */
    @Override
    public UserDto getSafetyUser(LoginUser loginUser) {
        // 为空直接返回
        if (loginUser == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "数据脱敏为空");
        }
        // 封装
        UserDto userDto = new UserDto();
        userDto.setId(loginUser.getUser().getId());
        userDto.setUserAccount(loginUser.getUser().getUserAccount());
        userDto.setUserName(loginUser.getUser().getUserName());
        userDto.setUserPhone(loginUser.getUser().getUserPhone());
        userDto.setUserAvatar(loginUser.getUser().getUserAvatar());
        userDto.setUserRole(loginUser.getUser().getUserRole());
        userDto.setUserStatus(loginUser.getUser().getUserStatus());

        return userDto;
    }


    /**
     * 登录
     *
     * @param user
     * @return
     */
    @Override
    public UserDto login(User user) {
        String userAccount = user.getUserAccount();
        String userPassword = user.getUserPassword();
        // 1. 校验
        if (StringUtils.isAnyBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号错误");
        }
        if (userPassword.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "密码错误");
        }


        // 先封装
        UsernamePasswordAuthenticationToken authenticationToken = new UsernamePasswordAuthenticationToken(
                user.getUserAccount(), user.getUserPassword());
        Authentication authenticate = authenticationManager.authenticate(authenticationToken);

        // 如果为空
        if (Objects.isNull(authenticate)) {
            return null;
        }

        // 使用userid生成token
        LoginUser loginUser = (LoginUser) authenticate.getPrincipal();
        String userId = loginUser.getUser().getId().toString();
        String jwt = JwtUtil.createJWT(userId);

        // authenticate存入redis
        redisCache.setCacheObject(userId, loginUser);


        // 脱敏
        UserDto safetyUser = getSafetyUser(loginUser);

        // 把token响应给前端并设置user权限
        safetyUser.setToken(jwt);

        safetyUser.setId(loginUser.getUser().getId());
        return safetyUser;
    }

    /**
     * 注册
     *
     * @param user
     * @return
     */
    @Override
    public Long register(User user) {

        String userAccount = user.getUserAccount();
        String userPassword = user.getUserPassword();

        if (StringUtils.isAnyBlank(userAccount, userPassword)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "参数为空");
        }
        if (userAccount.length() < 4) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户账号过短");
        }
        if (userPassword.length() < 8) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "用户密码过短");
        }
        synchronized (userAccount.intern()) {
            LambdaQueryWrapper<User> queryWrapper = new LambdaQueryWrapper<>();
            User one = userService.getOne(queryWrapper.eq(User::getUserAccount, user.getUserAccount()));
            if (one != null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "账号重复");
            }
            user.setUserPassword(passwordEncoder.encode(userPassword));
            if (StringUtils.isAnyBlank(user.getUserRole())) {
                user.setUserRole("ROLE_USER");
            }
            user.setUserStatus(1L);
            if (!userService.save(user)) {
                throw new BusinessException(ErrorCode.SYSTEM_ERROR, "注册失败，数据库错误");
            }
            return user.getId();
        }
    }

    /**
     * 退出登录
     */
    @Override
    public void logout() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof String) {
            redisCache.deleteObject((String) principal);
        }
        SecurityContextHolder.clearContext();
        log.info("退出登录");
    }
}
