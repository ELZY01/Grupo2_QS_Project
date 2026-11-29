package com.studymatch.dto;

/**
 * Texto lido de um documento importado no separador "Trabalho".
 *
 * @param fileName  nome do ficheiro enviado
 * @param text      texto do documento, pronto a rever no editor
 * @param truncated {@code true} se o texto passava do limite do enunciado e foi cortado
 */
public record DocumentTextResponse(String fileName, String text, boolean truncated) {
}
