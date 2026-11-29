package com.studymatch.controller;

import com.studymatch.service.GiphyService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Pesquisa de GIFs do GIPHY para os chats (Issue #138). Basta ter sessão (SecurityConfig).
 */
@RestController
@RequestMapping("/api/gifs")
public class GifController {

    private final GiphyService giphy;

    public GifController(GiphyService giphy) {
        this.giphy = giphy;
    }

    /** Resultado da pesquisa: se o GIPHY está disponível e os GIFs encontrados. */
    public record GifResults(boolean enabled, List<GiphyService.Gif> gifs) {
    }

    /** GET /api/gifs?q=… — GIFs para o texto; sem texto, os GIFs em alta. */
    @GetMapping
    public GifResults search(@RequestParam(value = "q", required = false) String query) {
        if (!giphy.enabled()) {
            return new GifResults(false, List.of());
        }
        return new GifResults(true, giphy.search(query));
    }
}
