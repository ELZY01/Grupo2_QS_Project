package com.studymatch.dto;

import com.studymatch.grouping.ProjectInsights;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Separador "Projetos" do aluno (Issue #137): as UCs em que está inscrito, os projetos
 * de cada uma e o grupo em que ficou, com a explicação e as sugestões.
 *
 * @param unreadCount    nº de projetos com novidades que o aluno ainda não abriu (a notificação)
 * @param unreadMessages nº de mensagens novas nos chats dos grupos (Issue #138)
 * @param courseUnits   UCs em que o aluno está inscrito, por ano, semestre e nome
 * @param otherProjects projetos sem UC (do admin) ou de uma UC em que já não está inscrito
 */
public record StudentProjectsResponse(int unreadCount, long unreadMessages, List<UnitProjects> courseUnits,
                                      List<Project> otherProjects) {

    /** Só os contadores (o que o ecrã pergunta a cada 20 s). */
    public record Unread(int unreadCount, long unreadMessages) {
    }

    /** Uma UC e os seus projetos (pode não ter nenhum). */
    public record UnitProjects(Long id, String code, String name, Integer academicYear, Integer semester,
                               List<Project> projects) {
    }

    /**
     * Um projeto (contexto de grupos).
     *
     * @param updatedAt última mudança do trabalho ou dos grupos
     * @param unread    {@code true} se o aluno nunca o abriu ou se mudou depois de o abrir
     * @param group     o grupo do aluno na geração mais recente, ou {@code null} se ainda não tem
     * @param evaluationOpen se a avaliação entre pares está aberta (Issue #26)
     * @param evaluationDone se o aluno já avaliou todos os colegas
     * @param grade          nota do aluno no trabalho (0 a 20); só aparece depois de avaliar os colegas
     * @param passed         aprovado (9,5 ou mais), ou {@code null} sem nota
     */
    public record Project(Long contextId, String name, String description, LocalDate dueDate, Integer groupSize,
                          LocalDateTime updatedAt, boolean unread, Group group, boolean evaluationOpen,
                          boolean evaluationDone, Double grade, Boolean passed) {
    }

    /**
     * O grupo do aluno.
     *
     * @param id             ID do grupo (para abrir os chats, Issue #138)
     * @param unreadMessages mensagens novas nos dois chats do grupo
     * @param generated {@code true} se veio do algoritmo; {@code false} se foi feito à mão
     * @param balanced  se a média do grupo está dentro do limite em relação aos outros grupos
     * @param areas     cada área: coberta ou não, quem é o mais forte e o nível do próprio aluno
     */
    public record Group(Long id, int number, long unreadMessages, boolean generated, boolean balanced,
                        List<Member> members,
                        List<ProjectInsights.Area> areas, List<String> reasons,
                        List<ProjectInsights.Suggestion> suggestions) {
    }

    /**
     * Um membro do grupo. Dos colegas só se mostra a área mais forte (RN26).
     *
     * @param me            {@code true} para o próprio aluno
     * @param strongestArea código da área mais forte, ou {@code null} sem perfil
     */
    public record Member(Long id, String studentNumber, String name, String email, boolean me,
                         String strongestArea) {
    }
}
