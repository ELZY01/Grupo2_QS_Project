
package com.studymatch.controller;

import com.studymatch.dto.CsvImportResponse;
import com.studymatch.security.AuthenticatedUser;
import com.studymatch.service.CsvImportService;

import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/teacher/course-units")
public class CsvImportController {

    private final CsvImportService csvImportService;

    public CsvImportController(CsvImportService csvImportService) {
        this.csvImportService = csvImportService;
    }

    /**
     * Importa estudantes e notas através de um ficheiro CSV.
     */
    @PostMapping(
            value = "/{courseUnitId}/import",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    public CsvImportResponse importCsv(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long courseUnitId,
            @RequestParam("file") MultipartFile file) {

        return csvImportService.importCsv(
                user.id(),
                courseUnitId,
                file
        );
    }
}
