package com.studymatch.controller;

import com.studymatch.dto.DocumentTextResponse;
import com.studymatch.service.DocumentTextService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;

/**
 * Importar o enunciado de um trabalho a partir de um documento (separador "Trabalho").
 * Só para docentes: está em /api/teacher/** (SecurityConfig).
 */
@RestController
@RequestMapping("/api/teacher/documents")
public class TeacherDocumentController {

    private final DocumentTextService documents;

    public TeacherDocumentController(DocumentTextService documents) {
        this.documents = documents;
    }

    /**
     * POST /api/teacher/documents/text (multipart, campo "file")
     * Devolve o texto de um PDF, Word (.docx) ou TXT. Não guarda nada.
     */
    @PostMapping(value = "/text", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public DocumentTextResponse text(@RequestParam("file") MultipartFile file) throws IOException {
        return documents.extract(file.getOriginalFilename(), file.getBytes());
    }
}
