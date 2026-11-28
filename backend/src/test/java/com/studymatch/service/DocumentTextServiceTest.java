package com.studymatch.service;

import com.studymatch.dto.DocumentTextResponse;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Importar o enunciado de um trabalho (separador "Trabalho", Issue #106):
 * PDF, Word (.docx) e texto passam a texto simples, já arrumado.
 */
class DocumentTextServiceTest {

    private final DocumentTextService service = new DocumentTextService();

    @Test
    void readsATextFileInUtf8WithoutTheBom() {
        byte[] content = "﻿Enunciado: criar uma aplicação.".getBytes(StandardCharsets.UTF_8);

        DocumentTextResponse result = service.extract("enunciado.txt", content);

        assertEquals("enunciado.txt", result.fileName());
        assertEquals("Enunciado: criar uma aplicação.", result.text());
        assertFalse(result.truncated());
    }

    @Test
    void readsAnOldWindowsTextFile() {
        byte[] content = "Aplicação de gestão".getBytes(Charset.forName("windows-1252"));

        assertEquals("Aplicação de gestão", service.extract("ENUNCIADO.TXT", content).text());
    }

    @Test
    void readsMarkdownAsText() {
        assertEquals("# Projeto\n\n- entregar", service.extract("README.md",
                "# Projeto\n\n- entregar\n".getBytes(StandardCharsets.UTF_8)).text());
    }

    @Test
    void readsTheParagraphsOfAWordDocument() throws IOException {
        byte[] docx = docx("""
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main"><w:body>
                <w:p><w:r><w:t>Projeto final</w:t></w:r></w:p>
                <w:p><w:r><w:t xml:space="preserve">Entrega: </w:t></w:r><w:r><w:t>15 de dezembro</w:t></w:r></w:p>
                <w:p><w:r><w:t>Nota</w:t><w:tab/><w:t>20%</w:t><w:br/><w:t>Relatório &amp; código</w:t></w:r></w:p>
                </w:body></w:document>""");

        assertEquals("Projeto final\nEntrega: 15 de dezembro\nNota\t20%\nRelatório & código",
                service.extract("enunciado.docx", docx).text());
    }

    @Test
    void aWordDocumentWithAnExternalEntityIsNotFollowed() throws IOException {
        // XXE: o leitor não aceita DTD, por isso nunca lê ficheiros do servidor.
        byte[] docx = docx("""
                <?xml version="1.0"?><!DOCTYPE d [<!ENTITY x SYSTEM "file:///etc/passwd">]>
                <w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
                <w:body><w:p><w:r><w:t>&x;</w:t></w:r></w:p></w:body></w:document>""");

        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.extract("mau.docx", docx));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
    }

    @Test
    void readsTheTextOfAPdf() throws IOException {
        DocumentTextResponse result = service.extract("enunciado.pdf", pdf("Projeto final de QS", null));

        assertEquals("Projeto final de QS", result.text());
    }

    @Test
    void aPdfWithAPasswordIsRefusedWithAClearMessage() throws IOException {
        assertBadRequest("enunciado.pdf", pdf("Segredo", "abc"), "palavra-passe");
    }

    @Test
    void aPdfWithoutTextLooksLikeAScan() throws IOException {
        assertBadRequest("digitalizado.pdf", pdf(null, null), "não tem texto");
    }

    @Test
    void brokenFilesGive400() {
        assertBadRequest("partido.pdf", "não é um pdf".getBytes(StandardCharsets.UTF_8), "PDF válido");
        assertBadRequest("partido.docx", "não é um zip".getBytes(StandardCharsets.UTF_8), "Word (.docx) válido");
    }

    @Test
    void aZipWithoutTheWordBodyIsNotAWordDocument() throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("outra/coisa.xml"));
            zip.write("<a/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        assertBadRequest("enunciado.docx", out.toByteArray(), "Word (.docx) válido");
    }

    @ParameterizedTest
    @ValueSource(strings = {"enunciado.doc", "enunciado.exe", "enunciado", "imagem.png"})
    void otherFormatsAreNotSupported(String fileName) {
        assertBadRequest(fileName, new byte[]{1, 2, 3}, "Formato não suportado");
    }

    @Test
    void anEmptyFileGives400() {
        assertBadRequest("vazio.txt", new byte[0], "vazio");
        assertBadRequest("vazio.txt", null, "vazio");
        assertBadRequest("so-espacos.txt", "  \n\n ".getBytes(StandardCharsets.UTF_8), "não tem texto");
    }

    @Test
    void aVeryLongDocumentIsCutAtTheLimit() {
        String text = "a".repeat(DocumentTextService.MAX_TEXT_LENGTH + 10);

        DocumentTextResponse result = service.extract("longo.txt", text.getBytes(StandardCharsets.UTF_8));

        assertTrue(result.truncated());
        assertEquals(DocumentTextService.MAX_TEXT_LENGTH, result.text().length());
    }

    @Test
    void normalizeUnifiesLineEndsAndRemovesNoise() {
        assertEquals("Título\n\nTexto com espaços\nFim",
                DocumentTextService.normalize("  \r\nTítulo  \r\n\r\n\r\n\r\nTexto com espaços\t \rFim\u0000\n\n"));
    }

    @Test
    void theExtensionDecidesTheFormat() {
        assertEquals("pdf", DocumentTextService.extension("Enunciado.Final.PDF"));
        assertEquals("", DocumentTextService.extension("sem-extensao"));
        assertEquals("", DocumentTextService.extension(null));
    }

    // --- Ajudas -----------------------------------------------------------

    private void assertBadRequest(String fileName, byte[] content, String message) {
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> service.extract(fileName, content));
        assertEquals(HttpStatus.BAD_REQUEST, e.getStatusCode());
        assertTrue(e.getReason().contains(message), e.getReason());
    }

    /** Um .docx mínimo: só o word/document.xml dentro de um zip. */
    private static byte[] docx(String documentXml) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("[Content_Types].xml"));
            zip.write("<Types/>".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
            zip.putNextEntry(new ZipEntry("word/document.xml"));
            zip.write(documentXml.getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return out.toByteArray();
    }

    /** PDF de uma página com {@code text} (ou sem texto), protegido por {@code password} se não for null. */
    private static byte[] pdf(String text, String password) throws IOException {
        try (PDDocument document = new PDDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            document.addPage(page);
            if (text != null) {
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    stream.beginText();
                    stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                    stream.newLineAtOffset(72, 700);
                    stream.showText(text);
                    stream.endText();
                }
            }
            if (password != null) {
                StandardProtectionPolicy policy = new StandardProtectionPolicy("dono", password, new AccessPermission());
                policy.setEncryptionKeyLength(128);
                document.protect(policy);
            }
            document.save(out);
            return out.toByteArray();
        }
    }
}
