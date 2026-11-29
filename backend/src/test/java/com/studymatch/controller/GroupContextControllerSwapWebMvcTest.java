package com.studymatch.controller;

import com.studymatch.dto.SwapStudentsRequest;
import com.studymatch.dto.SwapStudentsResponse;
import com.studymatch.service.GroupGenerationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(GroupContextController.class)
@AutoConfigureMockMvc(addFilters = false)
class GroupContextControllerSwapWebMvcTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GroupGenerationService groupGenerationService;

    @Test
    void swapStudents_validRequest_returns200WithSwapResponse() throws Exception {
        SwapStudentsResponse.SwapAudit audit = new SwapStudentsResponse.SwapAudit(
                10L,
                "professor@upt.pt",
                LocalDateTime.of(2026, 11, 29, 15, 0),
                1L,
                1,
                2L,
                2
        );

        SwapStudentsResponse response = new SwapStudentsResponse(
                5L,
                1,
                0.5,
                0.2,
                true,
                null,
                audit,
                List.of()
        );

        when(groupGenerationService.swapStudents(
                eq(5L),
                any(SwapStudentsRequest.class),
                anyString()
        )).thenReturn(response);

        mockMvc.perform(post("/api/group-contexts/5/swap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstStudentId": 1,
                                  "secondStudentId": 2
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contextId").value(5))
                .andExpect(jsonPath("$.generationNumber").value(1))
                .andExpect(jsonPath("$.balanced").value(true))
                .andExpect(jsonPath("$.swap.id").value(10))
                .andExpect(jsonPath("$.swap.performedBy").value("professor@upt.pt"));

        verify(groupGenerationService).swapStudents(
                eq(5L),
                eq(new SwapStudentsRequest(1L, 2L)),
                eq("ADMIN")
        );
    }

    @Test
    void swapStudents_serviceThrowsBadRequest_returns400() throws Exception {
        when(groupGenerationService.swapStudents(
                eq(5L),
                any(SwapStudentsRequest.class),
                anyString()
        )).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alunos inválidos"));

        mockMvc.perform(post("/api/group-contexts/5/swap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstStudentId": 1,
                                  "secondStudentId": 1
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void swapStudents_serviceThrowsNotFound_returns404() throws Exception {
        when(groupGenerationService.swapStudents(
                eq(999L),
                any(SwapStudentsRequest.class),
                anyString()
        )).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Contexto não encontrado"));

        mockMvc.perform(post("/api/group-contexts/999/swap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "firstStudentId": 1,
                                  "secondStudentId": 2
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}