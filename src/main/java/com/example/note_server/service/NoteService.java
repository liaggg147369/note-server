package com.example.note_server.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.example.note_server.common.BusinessException;
import com.example.note_server.dto.PageResult;
import com.example.note_server.entity.Note;
import com.example.note_server.mapper.NoteMapper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class NoteService {

    private final NoteMapper noteMapper;

    public NoteService(NoteMapper noteMapper) {
        this.noteMapper = noteMapper;
    }

    /** 分页查询：只查当前登录用户自己的笔记，可按标题关键字过滤，按创建时间倒序（最新的在最前） */
    public PageResult<Note> page(long page, long size, String keyword, Long userId) {
        // 参数兜底：页码最小 1，每页 1~50 条，乱传也不会报错
        if (page < 1) {
            page = 1;
        }
        if (size < 1) {
            size = 10;
        }
        if (size > 50) {
            size = 50;
        }

        QueryWrapper<Note> wrapper = new QueryWrapper<>();
        // 只查自己的笔记：别人的数据在列表里根本看不到
        wrapper.eq("user_id", userId);
        if (StringUtils.hasText(keyword)) {
            wrapper.like("title", keyword);
        }
        wrapper.orderByDesc("created_at", "id");

        Page<Note> result = noteMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 按 id 查详情：不存在 404，不是自己的 403 */
    public Note getById(Long id, Long userId) {
        return getOwnedNote(id, userId);
    }

    /** 新增：userId 以 token 为准（忽略前端传来的 userId），id 和时间交给数据库生成 */
    public Note create(Note note, Long userId) {
        note.setId(null);
        note.setUserId(userId);
        note.setCreatedAt(null);
        note.setUpdatedAt(null);
        noteMapper.insert(note);
        return noteMapper.selectById(note.getId());
    }

    /** 修改：先确认是自己的笔记，只更新标题和内容，时间由数据库自动刷新 */
    public Note update(Long id, Note note, Long userId) {
        getOwnedNote(id, userId);
        Note toUpdate = new Note();
        toUpdate.setId(id);
        toUpdate.setTitle(note.getTitle());
        toUpdate.setContent(note.getContent());
        noteMapper.updateById(toUpdate);
        return noteMapper.selectById(id);
    }

    /** 删除：先确认是自己的笔记 */
    public void delete(Long id, Long userId) {
        getOwnedNote(id, userId);
        noteMapper.deleteById(id);
    }

    /**
     * 公共校验：笔记必须存在（否则 404），且属于当前登录用户（否则 403）。
     * 判断归属只能看数据库里的 user_id，绝不能信前端传上来的 userId。
     */
    private Note getOwnedNote(Long id, Long userId) {
        Note note = noteMapper.selectById(id);
        if (note == null) {
            throw new BusinessException(404, "笔记不存在");
        }
        if (!note.getUserId().equals(userId)) {
            throw new BusinessException(403, "无权操作该笔记");
        }
        return note;
    }
}
