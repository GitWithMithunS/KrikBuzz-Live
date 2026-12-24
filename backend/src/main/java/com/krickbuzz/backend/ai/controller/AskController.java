package com.krickbuzz.backend.ai.controller;

import com.krickbuzz.backend.ai.dto.AskRequest;
import com.krickbuzz.backend.ai.dto.AskResponse;
import com.krickbuzz.backend.ai.service.AskService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Authenticated entry point for grounded match questions. */
@RestController @RequestMapping("/api/matches/{id}/ask")
public class AskController {
    private final AskService ask;
    public AskController(AskService ask) { this.ask = ask; }

    /** Returns only an answer derived from the selected stored cycle. */
    @PostMapping
    public AskResponse answer(@PathVariable String id, @Valid @RequestBody AskRequest request) {
        return new AskResponse(ask.answer(id, request.cycle(), request.question()));
    }
}
