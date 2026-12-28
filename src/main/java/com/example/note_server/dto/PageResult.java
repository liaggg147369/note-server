package com.example.note_server.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 分页返回结构：前端拿 total 算总页数，拿 records 渲染当前页。
 * 例：{"total":3,"page":1,"size":2,"records":[{...},{...}]}
 */
@Data
@AllArgsConstructor
public class PageResult<T> {
    /** 总条数（不受分页影响） */
    private long total;
    /** 当前第几页（从 1 开始） */
    private long page;
    /** 每页条数 */
    private long size;
    /** 当前页的数据 */
    private List<T> records;

    public static <T> PageResult<T> of(long total, long page, long size, List<T> records) {
        return new PageResult<>(total, page, size, records);
    }
}
