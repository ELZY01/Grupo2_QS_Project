
package com.studymatch.dto;

/**
 * Representa um erro encontrado durante a importação CSV.
 *
 * Indica a linha onde ocorreu o erro e a respetiva descrição.
 */
public record CsvImportError(
        int line,
        String message
) {
}
