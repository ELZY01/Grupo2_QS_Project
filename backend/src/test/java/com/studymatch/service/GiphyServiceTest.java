package com.studymatch.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pesquisa de GIFs no GIPHY (Issue #138), sem ir à Internet: o pedido HTTP é simulado.
 */
class GiphyServiceTest {

    private static final String RESPONSE = """
            {"data":[
              {"id":"abc","title":"Party Time",
               "images":{"fixed_height":{"url":"https://media2.giphy.com/media/abc/200.gif","width":"356","height":"200"},
                         "fixed_height_small":{"url":"https://media2.giphy.com/media/abc/100.gif"}}},
              {"id":"evil","title":"Fora do GIPHY",
               "images":{"fixed_height":{"url":"https://evil.example.com/x.gif","width":"1","height":"1"}}},
              {"id":"nosmall",
               "images":{"fixed_height":{"url":"https://i.giphy.com/media/nosmall/200.gif","width":"x","height":"200"}}},
              {"id":"noimages"}
            ],"pagination":{"count":4}}
            """;

    @Test
    void searchesWithTheKeyAndKeepsOnlyGiphyImages() {
        List<URI> asked = new ArrayList<>();
        GiphyService giphy = new GiphyService("chave-secreta", uri -> {
            asked.add(uri);
            return RESPONSE;
        });

        List<GiphyService.Gif> gifs = giphy.search("  parabéns  ");

        assertEquals(1, asked.size());
        String url = asked.get(0).toString();
        assertTrue(url.startsWith("https://api.giphy.com/v1/gifs/search?api_key=chave-secreta"));
        assertTrue(url.contains("&q=parab%C3%A9ns"));
        assertTrue(url.contains("&rating=pg"));
        assertEquals(List.of("abc", "nosmall"), gifs.stream().map(GiphyService.Gif::id).toList());
        GiphyService.Gif party = gifs.get(0);
        assertEquals("Party Time", party.title());
        assertEquals("https://media2.giphy.com/media/abc/200.gif", party.url());
        assertEquals("https://media2.giphy.com/media/abc/100.gif", party.previewUrl());
        assertEquals(356, party.width());
        // Sem versão pequena usa a normal; sem título fica vazio; largura inválida conta 0.
        assertEquals(gifs.get(1).url(), gifs.get(1).previewUrl());
        assertEquals("", gifs.get(1).title());
        assertEquals(0, gifs.get(1).width());
    }

    @Test
    void withoutTextItShowsTheTrendingGifs() {
        List<URI> asked = new ArrayList<>();
        GiphyService giphy = new GiphyService("k", uri -> {
            asked.add(uri);
            return "{\"data\":[]}";
        });

        assertEquals(List.of(), giphy.search(null));
        assertTrue(asked.get(0).toString().startsWith("https://api.giphy.com/v1/gifs/trending?api_key=k"));
    }

    @Test
    void withoutAKeyTheSearchIsUnavailable() {
        GiphyService giphy = new GiphyService("", uri -> RESPONSE);

        assertFalse(giphy.enabled());
        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> giphy.search("gato"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatusCode());
        assertFalse(new GiphyService(null, uri -> RESPONSE).enabled());
    }

    @Test
    void whenGiphyFailsTheUserIsToldToTryAgain() {
        GiphyService giphy = new GiphyService("k", uri -> {
            throw new IllegalStateException("GIPHY respondeu 429");
        });

        ResponseStatusException e = assertThrows(ResponseStatusException.class, () -> giphy.search("gato"));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.getStatusCode());
    }

    @Test
    void aResponseWithoutDataHasNoGifs() {
        assertEquals(List.of(), GiphyService.parse("{\"meta\":{\"status\":200}}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://media.giphy.com/media/a/giphy.gif",
            "https://media0.giphy.com/media/a/200.gif",
            "https://media4.giphy.com/media/a/200.gif",
            "https://i.giphy.com/media/a/200.gif",
    })
    void imagesFromGiphyAreAccepted(String url) {
        assertTrue(GiphyService.isGiphyMedia(url));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "http://media.giphy.com/media/a/giphy.gif",
            "https://giphy.com/gifs/a",
            "https://media.giphy.com.evil.com/x.gif",
            "https://evil.com/media.giphy.com/x.gif",
            "javascript:alert(1)",
            "não é um url",
    })
    void otherAddressesAreRefused(String url) {
        assertFalse(GiphyService.isGiphyMedia(url));
    }

    @Test
    void emptyOrHugeAddressesAreRefused() {
        assertFalse(GiphyService.isGiphyMedia(null));
        assertFalse(GiphyService.isGiphyMedia("https://media.giphy.com/" + "a".repeat(500)));
    }
}
