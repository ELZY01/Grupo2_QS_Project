/**
 * Contador vermelho de novidades, como nas mensagens (#137).
 * Não aparece com 0; acima de 9 mostra "9+".
 *
 * @param {{ count: number, label?: string }} props
 */
export default function UnreadBadge({ count, label }) {
  if (!count) return null;
  return (
    <span className="sx-badge" role="img" aria-label={label ?? `${count} ${count === 1 ? 'novidade' : 'novidades'}`}>
      {count > 9 ? '9+' : count}
    </span>
  );
}
