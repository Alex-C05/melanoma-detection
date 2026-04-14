package com.melanin.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String userName;
    private String userAccount;
    private String userPassword;
    private String userPhone;
    private String userAvatar;
    private String userRole;
    private Long userStatus;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
