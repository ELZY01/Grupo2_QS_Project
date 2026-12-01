
package com.studymatch.dto;

import java.util.List;

/**
 * Representa o resultado de uma importação CSV.
 */
public record CsvImportResponse(
        int totalRows,
        int studentsCreated,
        int studentsAlreadyExisted,
        int enrollmentsImported,
        List<CsvImportError> errors
) {
}
