import { useEffect, useState } from 'react';
import { searchGifs } from '../api/chatApi';

/**
 * Pesquisa de GIFs do GIPHY (#138). Sem texto mostra os GIFs em alta; ao escrever, pesquisa
 * (com uma pequena espera para não pedir a cada tecla). Clicar num GIF envia-o.
 *
 * @param {{ onPick: Function, delayMs?: number }} props onPick(gif) com { url, title, … }
 */
export default function GiphyPicker({ onPick, delayMs = 350 }) {
  const [query, setQuery] = useState('');
  const [result, setResult] = useState(null);
  const [error, setError] = useState(null);

  useEffect(() => {
    let alive = true;
    const id = setTimeout(() => {
      searchGifs(query)
        .then((data) => {
          if (!alive) return;
          setResult(data);
          setError(null);
        })
        .catch((err) => alive && setError(err.message));
    }, query ? delayMs : 0);
    return () => {
      alive = false;
      clearTimeout(id);
    };
  }, [query, delayMs]);

  return (
    <div className="giphy" role="dialog" aria-label="GIFs do GIPHY">
      <input
        type="search"
        value={query}
        onChange={(e) => setQuery(e.target.value)}
        placeholder="Pesquisar GIFs no GIPHY…"
        aria-label="Pesquisar GIFs"
        autoFocus
      />
      {error && <p className="chat-error" role="alert">{error}</p>}
      {result && !result.enabled && (
        <p className="giphy-off">
          A pesquisa do GIPHY não está disponível neste servidor (falta a chave). Podes enviar um GIF do
          computador com 📎.
        </p>
      )}
      {result?.enabled && result.gifs.length === 0 && <p className="giphy-off">Nenhum GIF encontrado.</p>}
      {result?.enabled && result.gifs.length > 0 && (
        <ul className="giphy-grid">
          {result.gifs.map((gif) => (
            <li key={gif.id}>
              <button type="button" onClick={() => onPick(gif)} aria-label={`Enviar GIF ${gif.title || gif.id}`}>
                <img src={gif.previewUrl} alt={gif.title || 'GIF'} loading="lazy" referrerPolicy="no-referrer" />
              </button>
            </li>
          ))}
        </ul>
      )}
      <p className="giphy-credit">Powered by GIPHY</p>
    </div>
  );
}
