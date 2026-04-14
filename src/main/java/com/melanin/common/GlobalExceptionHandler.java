package com.melanin.common;


import com.melanin.common.enums.ErrorCode;
import com.melanin.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.RestController;

import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;


/**
 * 全局异常处理
 * @author Atanycosts
 * @date 2024/4/9
 */
@ControllerAdvice(annotations = {RestController.class, Controller.class})
@ResponseBody
@Slf4j
public class GlobalExceptionHandler implements AuthenticationFailureHandler {

    /**
     * BusinessException异常处理
     *
     * @param e
     * @return
     */
    @ExceptionHandler(BusinessException.class)
    public BaseResponse<?> businessExceptionHandler(BusinessException e) {
        log.error("businessException: " + e.getMessage(), e);
        return ResultUtils.error(e.getCode(), e.getMessage());
    }

    /**
     * RuntimeException异常处理
     *
     * @param e
     * @return
     */
    @ExceptionHandler(RuntimeException.class)
    public BaseResponse<?> runtimeExceptionHandler(RuntimeException e) {
        log.error("runtimeException", e);
        return ResultUtils.error(ErrorCode.SYSTEM_ERROR, e.getMessage());
    }
    /**
     * 登录用户名或密码不正确的403处理方法
     * @param bx
     */
    @ExceptionHandler({BadCredentialsException.class})
    public BaseResponse<String> exceptionHandler(BadCredentialsException bx) {
        log.error(bx.getMessage());
        return ResultUtils.error(ErrorCode.NOT_FOUND_ERROR,"用户名或密码错误");
    }

    /**
     * 登录时账号不对的异常处理方法
     *
     * @return
     */
    //@ExceptionHandler(RuntimeException.class)
    //public BaseResponse<String> exceptionHandler(RuntimeException rx) {
    //
    //    LocalDateTime now = LocalDateTime.now(); // 获取当前时间
    //
    //    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    //    String formattedDateTime = now.format(formatter);
    //    log.info("异常时间点 : " + formattedDateTime);
    //    log.error(rx.getMessage());
    //    if (rx.getMessage().contains("用户名或密码错误")) {
    //        return R.error("用户名或密码错误");
    //    } else if (rx.getMessage().contains("不允许访问")) {
    //        return R.error("权限不足,不允许访问: " + formattedDateTime);
    //    }
    //    return R.error("没预料的异常,请联系管理员: "+ formattedDateTime);
    //}


    /**
     * @param request
     * @param response
     * @param exception
     * @throws IOException
     * @throws ServletException
     */
    @Override
    public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response, AuthenticationException exception) throws IOException, ServletException {

    }
}
