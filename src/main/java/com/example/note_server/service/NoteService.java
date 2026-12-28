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

    /** 分页查询：可按标题关键字过滤，按创建时间倒序（最新的在最前） */
    public PageResult<Note> page(long page, long size, String keyword) {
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
        if (StringUtils.hasText(keyword)) {
            wrapper.like("title", keyword);
        }
        wrapper.orderByDesc("created_at", "id");

        Page<Note> result = noteMapper.selectPage(new Page<>(page, size), wrapper);
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), result.getRecords());
    }

    /** 按 id 查详情：查不到就抛业务异常 404 */
    public Note getById(Long id) {
        Note note = noteMapper.selectById(id);
        if (note == null) {
            throw new BusinessException(404, "笔记不存在");
        }
        return note;
    }

    /** 新增：忽略前端传来的 id 和时间，交给数据库自增/默认值生成 */
    public Note create(Note note) {
        if (note.getUserId() == null) {
            throw new BusinessException(400, "userId 不能为空");
        }
        note.setId(null);
        note.setCreatedAt(null);
        note.setUpdatedAt(null);
        noteMapper.insert(note);
        return noteMapper.selectById(note.getId());
    }

    /** 修改：先确认存在，只更新标题和内容，时间由数据库自动刷新 */
    public Note update(Long id, Note note) {
        getById(id);
        Note toUpdate = new Note();
        toUpdate.setId(id);
        toUpdate.setTitle(note.getTitle());
        toUpdate.setContent(note.getContent());
        noteMapper.updateById(toUpdate);
        return noteMapper.selectById(id);
    }

    /** 删除：先确认存在，不存在返回 404 */
    public void delete(Long id) {
        getById(id);
        noteMapper.deleteById(id);
    }
}
