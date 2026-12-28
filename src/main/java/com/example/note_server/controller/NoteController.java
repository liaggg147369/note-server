package com.example.note_server.controller;

import com.example.note_server.common.Result;
import com.example.note_server.dto.PageResult;
import com.example.note_server.entity.Note;
import com.example.note_server.service.NoteService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "笔记管理", description = "备忘录的增删改查")
@SecurityRequirement(name = "bearerAuth")
@RestController
@RequestMapping("/api/notes")
public class NoteController {

    private final NoteService noteService;

    public NoteController(NoteService noteService) {
        this.noteService = noteService;
    }

    /** 分页查询列表：GET /api/notes?page=1&size=10&keyword=Java */
    @Operation(summary = "分页查询笔记列表")
    @GetMapping
    public Result<PageResult<Note>> list(@RequestParam(defaultValue = "1") long page,
                                         @RequestParam(defaultValue = "10") long size,
                                         @RequestParam(required = false) String keyword) {
        return Result.ok(noteService.page(page, size, keyword));
    }

    /** 查详情：GET /api/notes/1 */
    @Operation(summary = "查询笔记详情")
    @GetMapping("/{id}")
    public Result<Note> detail(@PathVariable Long id) {
        return Result.ok(noteService.getById(id));
    }

    /** 新增：POST /api/notes */
    @Operation(summary = "新增笔记")
    @PostMapping
    public Result<Note> create(@Valid @RequestBody Note note) {
        return Result.ok(noteService.create(note));
    }

    /** 修改：PUT /api/notes/1 */
    @Operation(summary = "修改笔记")
    @PutMapping("/{id}")
    public Result<Note> update(@PathVariable Long id, @Valid @RequestBody Note note) {
        return Result.ok(noteService.update(id, note));
    }

    /** 删除：DELETE /api/notes/1 */
    @Operation(summary = "删除笔记")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        noteService.delete(id);
        return Result.ok();
    }
}
