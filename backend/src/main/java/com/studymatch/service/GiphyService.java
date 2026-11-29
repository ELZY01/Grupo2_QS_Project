package com.studymatch.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.json.JsonParserFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Pattern;

/**
 * Pesquisa de GIFs no GIPHY para os chats (Issue #138).
 *
 * <p>A chave da API fica só no backend ({@code GIPHY_API_KEY}); o frontend pede os GIFs por aqui.
 * Sem chave, a pesquisa não está disponível (503) e os alunos podem continuar a enviar GIFs do computador.
 * No chat só se aceitam endereços de imagens do próprio GIPHY ({@link #isGiphyMedia(String)}).
 */
@Service
public class GiphyService {

    static final String API = "https://api.giphy.com/v1/gifs/";
    static final int MAX_RESULTS = 24;

    /** media.giphy.com, media0…media4.giphy.com e i.giphy.com. */
    private static final Pattern MEDIA_HOST = Pattern.compile("^(media\\d*|i)\\.giphy\\.com$");

    private final String apiKey;
    private final Function<URI, String> fetch;

    @Autowired
    public GiphyService(@Value("${studymatch.giphy.api-key:}") String apiKey) {
        this(apiKey, GiphyService::get);
    }

    GiphyService(String apiKey, Function<URI, String> fetch) {
        this.apiKey = apiKey;
        this.fetch = fetch;
    }

    /**
     * Um GIF dos resultados.
     *
     * @param url        GIF para o chat (altura fixa de 200 px)
     * @param previewUrl versão pequena para a grelha de resultados
     */
    public record Gif(String id, String title, String url, String previewUrl, int width, int height) {
    }

    /** {@code true} se há chave da API. */
    public boolean enabled() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * GIFs para uma pesquisa; sem texto, os GIFs em alta.
     *
     * @throws ResponseStatusException 503 sem chave ou se o GIPHY não responder
     */
    public List<Gif> search(String query) {
        if (!enabled()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "A pesquisa de GIFs não está disponível (falta a chave do GIPHY no servidor).");
        }
        String q = query == null ? "" : query.strip();
        String common = "api_key=" + encode(apiKey) + "&limit=" + MAX_RESULTS + "&rating=pg";
        URI uri = URI.create(q.isEmpty()
                ? API + "trending?" + common
                : API + "search?" + common + "&lang=pt&q=" + encode(q.length() > 50 ? q.substring(0, 50) : q));
        String body;
        try {
            body = fetch.apply(uri);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "O GIPHY não respondeu. Tenta outra vez.");
        }
        return parse(body);
    }

    /** Lê a resposta do GIPHY (data[].images.fixed_height e fixed_height_small). */
    @SuppressWarnings("unchecked")
    static List<Gif> parse(String body) {
        Map<String, Object> json = JsonParserFactory.getJsonParser().parseMap(body);
        List<Gif> gifs = new ArrayList<>();
        Object data = json.get("data");
        if (!(data instanceof List<?> items)) {
            return gifs;
        }
        for (Object item : items) {
            if (!(item instanceof Map<?, ?> gif) || !(gif.get("images") instanceof Map<?, ?> images)) {
                continue;
            }
            Map<String, Object> full = (Map<String, Object>) images.get("fixed_height");
            Map<String, Object> small = images.get("fixed_height_small") instanceof Map<?, ?> s
                    ? (Map<String, Object>) s : full;
            if (full == null || !isGiphyMedia(String.valueOf(full.get("url")))) {
                continue;
            }
            Object title = gif.get("title");
            gifs.add(new Gif(String.valueOf(gif.get("id")), title == null ? "" : String.valueOf(title),
                    String.valueOf(full.get("url")), String.valueOf(small.get("url")),
                    number(full.get("width")), number(full.get("height"))));
        }
        return gifs;
    }

    /** Só endereços https de imagens do GIPHY podem ir para o chat (nada de imagens de outros sites). */
    public static boolean isGiphyMedia(String url) {
        if (url == null || url.length() > 500) {
            return false;
        }
        try {
            URI uri = URI.create(url);
            return "https".equals(uri.getScheme()) && uri.getHost() != null
                    && MEDIA_HOST.matcher(uri.getHost().toLowerCase(Locale.ROOT)).matches();
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static int number(Object value) {
        try {
            return Integer.parseInt(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String get(URI uri) {
        try {
            HttpResponse<String> response = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(5)).build()
                    .send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8)).GET().build(),
                            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                throw new IllegalStateException("GIPHY respondeu " + response.statusCode());
            }
            return response.body();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
