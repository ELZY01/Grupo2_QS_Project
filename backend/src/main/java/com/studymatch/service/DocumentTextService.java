package com.studymatch.service;

import com.studymatch.dto.DocumentTextResponse;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Passa um documento (PDF, Word .docx ou texto) para texto simples, para o docente
 * usar como enunciado do trabalho no separador "Trabalho".
 *
 * <p>Não guarda o ficheiro: devolve o texto, que o docente revê e guarda com o resto
 * da informação do trabalho (PUT .../group-contexts/{id}).
 */
@Service
public class DocumentTextService {

    /** Igual ao limite do enunciado em {@link TeacherGroupService}. */
    static final int MAX_TEXT_LENGTH = TeacherGroupService.MAX_DESCRIPTION_LENGTH;

    /** Um document.xml maior do que isto não é um enunciado (e protege contra zip bombs). */
    static final int MAX_DOCX_XML_BYTES = 20 * 1024 * 1024;

    private static final String DOCX_BODY = "word/document.xml";

    /**
     * @param fileName nome original do ficheiro (a extensão decide o formato)
     * @param content  conteúdo do ficheiro
     * @return o texto, já arrumado, e se foi cortado por ser maior do que o limite
     * @throws ResponseStatusException 400 se o ficheiro está vazio, não é suportado ou não tem texto
     */
    public DocumentTextResponse extract(String fileName, byte[] content) {
        if (content == null || content.length == 0) {
            throw badRequest("O ficheiro está vazio.");
        }
        String text = switch (extension(fileName)) {
            case "pdf" -> pdf(content);
            case "docx" -> docx(content);
            case "txt", "md" -> plain(content);
            default -> throw badRequest("Formato não suportado. Usa um PDF, um Word (.docx) ou um ficheiro de texto (.txt).");
        };
        String clean = normalize(text);
        if (clean.isEmpty()) {
            throw badRequest("O ficheiro não tem texto que se consiga ler (um PDF digitalizado é só imagem).");
        }
        boolean truncated = clean.length() > MAX_TEXT_LENGTH;
        return new DocumentTextResponse(fileName, truncated ? clean.substring(0, MAX_TEXT_LENGTH) : clean, truncated);
    }

    static String extension(String fileName) {
        if (fileName == null) {
            return "";
        }
        int dot = fileName.lastIndexOf('.');
        return dot < 0 ? "" : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private static String pdf(byte[] content) {
        try (PDDocument document = Loader.loadPDF(content)) {
            return new PDFTextStripper().getText(document);
        } catch (InvalidPasswordException e) {
            throw badRequest("O PDF está protegido por palavra-passe.");
        } catch (IOException e) {
            throw badRequest("O ficheiro não é um PDF válido.");
        }
    }

    /**
     * Um .docx é um zip; o texto está em word/document.xml, em elementos w:t,
     * com um parágrafo por w:p. Lê-se com StAX, sem DTD nem entidades externas (XXE).
     */
    private static String docx(byte[] content) {
        byte[] xml = null;
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(content))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (DOCX_BODY.equals(entry.getName())) {
                    xml = readLimited(zip, MAX_DOCX_XML_BYTES);
                    break;
                }
            }
        } catch (IOException e) {
            throw badRequest("O ficheiro não é um Word (.docx) válido.");
        }
        if (xml == null) {
            throw badRequest("O ficheiro não é um Word (.docx) válido.");
        }

        XMLInputFactory factory = XMLInputFactory.newFactory();
        factory.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        factory.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        StringBuilder text = new StringBuilder();
        try {
            XMLStreamReader reader = factory.createXMLStreamReader(new ByteArrayInputStream(xml));
            boolean inText = false;
            while (reader.hasNext()) {
                int event = reader.next();
                if (event == XMLStreamConstants.START_ELEMENT) {
                    switch (reader.getLocalName()) {
                        case "t" -> inText = true;
                        case "tab" -> text.append('\t');
                        case "br", "cr" -> text.append('\n');
                        default -> { }
                    }
                } else if (event == XMLStreamConstants.END_ELEMENT) {
                    switch (reader.getLocalName()) {
                        case "t" -> inText = false;
                        case "p" -> text.append('\n');
                        default -> { }
                    }
                } else if (inText && (event == XMLStreamConstants.CHARACTERS || event == XMLStreamConstants.CDATA)) {
                    text.append(reader.getText());
                }
            }
            reader.close();
        } catch (XMLStreamException e) {
            throw badRequest("O ficheiro não é um Word (.docx) válido.");
        }
        return text.toString();
    }

    private static byte[] readLimited(InputStream in, int limit) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buffer = new byte[8192];
        int read;
        while ((read = in.read(buffer)) != -1) {
            if (out.size() + read > limit) {
                throw badRequest("O documento é demasiado grande.");
            }
            out.write(buffer, 0, read);
        }
        return out.toByteArray();
    }

    /** UTF-8 (com ou sem BOM); se não for UTF-8 válido, lê como Windows-1252 (Bloco de Notas antigo). */
    private static String plain(byte[] content) {
        try {
            String text = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(content))
                    .toString();
            return text.startsWith("﻿") ? text.substring(1) : text;
        } catch (CharacterCodingException e) {
            return new String(content, Charset.forName("windows-1252"));
        }
    }

    /**
     * Fins de linha iguais, sem carateres de controlo nem espaços no fim das linhas,
     * e no máximo uma linha em branco seguida.
     */
    static String normalize(String text) {
        String unified = text.replace("\r\n", "\n").replace('\r', '\n')
                .replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]", "");
        StringBuilder out = new StringBuilder();
        int blank = 0;
        for (String line : unified.split("\n", -1)) {
            String trimmed = line.stripTrailing();
            if (trimmed.isEmpty()) {
                blank++;
                if (blank > 1) {
                    continue;
                }
            } else {
                blank = 0;
            }
            out.append(trimmed).append('\n');
        }
        return out.toString().strip();
    }

    private static ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
