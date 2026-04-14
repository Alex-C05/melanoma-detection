package com.melanin.common;


import lombok.Data;

/**
 * 分页请求
 * @author Atanycosts
 * @date 2024/4/9
 */
@Data
public class PageRequest {

    /**
     * 当前页号
     */
    private int current = 1;

    /**
     * 页面大小
     */
    private int pageSize = 10;

    /**
     * 排序字段
     */
    private String sortField;


}
