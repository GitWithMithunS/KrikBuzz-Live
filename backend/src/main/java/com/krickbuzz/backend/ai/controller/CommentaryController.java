package com.krickbuzz.backend.ai.controller;

import com.krickbuzz.backend.ai.dto.CommentaryResponse;
import com.krickbuzz.backend.ai.service.CommentaryStore;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Public catch-up endpoint for committed delivery commentary. */
@RestController @RequestMapping("/api/matches/{id}/commentary")
public class CommentaryController {
    private final CommentaryStore store;
    public CommentaryController(CommentaryStore store) { this.store = store; }

    /** Returns the next bounded completion-order page after a cursor. */
    @GetMapping
    public CommentaryResponse list(@PathVariable String id, @RequestParam(defaultValue = "0") long since) {
        return store.after(id, since, 256);
    }
}
