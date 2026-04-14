package com.melanin.model.dto;

import lombok.Data;

@Data
public class UserDto {
    private Long id;
    private String userName;
    private String userAccount;
    private String userRole;
    private Long userStatus;
    private String userPhone;
    private String userAvatar;
    /** 登录成功后返回 */
    private String token;
}
