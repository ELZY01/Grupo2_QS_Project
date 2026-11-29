import Mascot from '../mascot/Mascot.jsx';
import { AREAS, BASE_SPRITE, pickMascot } from '../mascot/mascot.js';
import './ProjectLobby.css';

/**
 * Pix de um membro do grupo. O próprio aluno aparece com o seu Pix completo (os seus níveis).
 * Dos colegas só se conhece a área mais forte (RN26), por isso aparecem com o Pix dessa área,
 * sem os acessórios que mostrariam os níveis das outras.
 */
function memberPix(member, myCompetencies) {
  if (member.me && myCompetencies?.length) {
    const mine = pickMascot(myCompetencies);
    return { layers: mine.layers, area: member.strongestArea ?? null };
  }
  if (!member.strongestArea || !AREAS[member.strongestArea]) {
    return { layers: [BASE_SPRITE], area: null };
  }
  return { layers: pickMascot([{ code: member.strongestArea, level: 4 }]).layers, area: member.strongestArea };
}

/**
 * Lobby do grupo, como num jogo (#137): os Pix dos membros entram um a um no lobby,
 * cada um à frente de uma bandeira com a cor da sua área mais forte, e ficam "prontos".
 * O próprio aluno tem a etiqueta "Tu". Com `prefers-reduced-motion` não há animação.
 *
 * @param {{ number: number, members: Array, myCompetencies?: Array, projectName: string }} props
 */
export default function ProjectLobby({ number, members, myCompetencies, projectName }) {
  return (
    <section className="plobby" aria-label={`Lobby do grupo ${number}`}>
      <span className="plobby-sun" aria-hidden="true" />
      <header className="plobby-head">
        <span className="plobby-title">Lobby · Grupo {number}</span>
        <span className="plobby-count" style={{ '--n': members.length }}>
          {members.length}/{members.length} prontos
        </span>
      </header>

      <ul className="plobby-squad">
        {members.map((member, index) => {
          const pix = memberPix(member, myCompetencies);
          const area = pix.area ? AREAS[pix.area] : null;
          return (
            <li
              key={member.id}
              className={`plobby-slot ${area ? `plobby-${area.key}` : 'plobby-none'} ${member.me ? 'me' : ''}`}
              style={{ '--i': index }}
            >
              <span className="plobby-flag" aria-hidden="true">
                <span>{area ? area.key : '?'}</span>
              </span>
              {member.me && <span className="plobby-you">Tu</span>}
              <span className="plobby-pix">
                <Mascot
                  layers={pix.layers}
                  alt={area ? `Pix de ${member.name}: ${area.label}` : `Pix de ${member.name}`}
                  size={58}
                />
              </span>
              <span className="plobby-name">{member.name.split(' ')[0]}</span>
              <span className="plobby-ready">Pronto ✓</span>
            </li>
          );
        })}
      </ul>
      <p className="plobby-caption">{projectName}</p>
    </section>
  );
}
