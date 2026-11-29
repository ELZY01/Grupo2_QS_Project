package com.studymatch.service;

import com.studymatch.dto.ChatDtos;
import com.studymatch.model.AppUser;
import com.studymatch.model.ChatAttachment;
import com.studymatch.model.ChatChannel;
import com.studymatch.model.ChatMessage;
import com.studymatch.model.ChatMessageStatus;
import com.studymatch.model.ChatRead;
import com.studymatch.model.CourseUnit;
import com.studymatch.model.GroupChatSettings;
import com.studymatch.model.GroupContext;
import com.studymatch.model.GroupMember;
import com.studymatch.model.Role;
import com.studymatch.model.StudentGroup;
import com.studymatch.repository.AppUserRepository;
import com.studymatch.repository.ChatAttachmentRepository;
import com.studymatch.repository.ChatMessageRepository;
import com.studymatch.repository.ChatReadRepository;
import com.studymatch.repository.CourseUnitRepository;
import com.studymatch.repository.CourseUnitTeacherRepository;
import com.studymatch.repository.GroupChatSettingsRepository;
import com.studymatch.repository.GroupContextRepository;
import com.studymatch.repository.GroupMemberRepository;
import com.studymatch.repository.StudentGroupRepository;
import com.studymatch.security.AuthenticatedUser;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Chats dos grupos (Issue #138).
 *
 * <ul>
 *   <li>Chat com o docente ({@link ChatChannel#TEACHER}): os alunos do grupo e o docente da UC.
 *       O docente decide se os alunos podem escrever. Se não puderem, a mensagem de um aluno fica
 *       como pedido ({@link ChatMessageStatus#PENDING}), que só o autor e o docente veem, até o
 *       docente o aceitar (passa a {@code VISIBLE}) ou recusar ({@code REJECTED}).</li>
 *   <li>Chat do grupo ({@link ChatChannel#STUDENTS}): só os alunos do grupo.</li>
 * </ul>
 * As mensagens podem levar um ficheiro (imagens e GIFs aparecem no chat).
 */
@Service
public class ChatService {

    /** Tipos que o frontend pode mostrar no chat (os outros ficam como ficheiro para descarregar). */
    static final Set<String> IMAGE_TYPES = Set.of("image/png", "image/jpeg", "image/gif", "image/webp");

    /** {@code true} se o tipo é uma imagem que se pode mostrar no chat. */
    public static boolean isImage(String type) {
        return type != null && IMAGE_TYPES.contains(type);
    }

    private final StudentGroupRepository groups;
    private final GroupMemberRepository members;
    private final GroupContextRepository contexts;
    private final CourseUnitRepository courseUnits;
    private final CourseUnitTeacherRepository teachers;
    private final AppUserRepository users;
    private final ChatMessageRepository messages;
    private final ChatAttachmentRepository attachments;
    private final GroupChatSettingsRepository settings;
    private final ChatReadRepository reads;

    public ChatService(StudentGroupRepository groups, GroupMemberRepository members, GroupContextRepository contexts,
                       CourseUnitRepository courseUnits, CourseUnitTeacherRepository teachers,
                       AppUserRepository users, ChatMessageRepository messages,
                       ChatAttachmentRepository attachments, GroupChatSettingsRepository settings,
                       ChatReadRepository reads) {
        this.groups = groups;
        this.members = members;
        this.contexts = contexts;
        this.courseUnits = courseUnits;
        this.teachers = teachers;
        this.users = users;
        this.messages = messages;
        this.attachments = attachments;
        this.settings = settings;
        this.reads = reads;
    }

    /** Quem está a ver e o que pode fazer neste grupo. */
    record Access(StudentGroup group, GroupContext context, boolean teacher, boolean member) {

        boolean canUse(ChatChannel channel) {
            return channel == ChatChannel.STUDENTS
                    ? member
                    : context.getCourseUnitId() != null && (member || teacher);
        }
    }

    // ---------------------------------------------------------------------
    // Leitura
    // ---------------------------------------------------------------------

    @Transactional(readOnly = true)
    public ChatDtos.Overview overview(AuthenticatedUser user, Long groupId) {
        Access access = access(user, groupId);
        StudentGroup group = access.group();
        GroupContext context = access.context();
        String unitName = context.getCourseUnitId() == null
                ? null
                : courseUnits.findById(context.getCourseUnitId()).map(CourseUnit::getName).orElse(null);
        List<String> names = members.findByGroup_IdOrderByStudent_StudentNumberAsc(groupId).stream()
                .map(member -> member.getStudent().getName())
                .toList();
        long pending = access.teacher()
                ? messages.countByGroupIdAndChannelAndStatus(groupId, ChatChannel.TEACHER, ChatMessageStatus.PENDING)
                : myPending(user, groupId);
        return new ChatDtos.Overview(groupId, group.getGroupNumber(), context.getId(), context.getName(), unitName,
                studentsCanWrite(groupId), access.canUse(ChatChannel.TEACHER), access.canUse(ChatChannel.STUDENTS),
                access.teacher(), names,
                access.canUse(ChatChannel.TEACHER) ? unread(user.id(), groupId, ChatChannel.TEACHER) : 0,
                access.canUse(ChatChannel.STUDENTS) ? unread(user.id(), groupId, ChatChannel.STUDENTS) : 0,
                pending);
    }

    /**
     * As últimas 200 mensagens que quem vê pode ler, da mais antiga para a mais recente.
     * Também marca o chat como lido (apaga a notificação).
     */
    @Transactional
    public List<ChatDtos.Message> messages(AuthenticatedUser user, Long groupId, ChatChannel channel) {
        Access access = requireChannel(user, groupId, channel);
        List<ChatMessage> latest = new ArrayList<>(messages.findTop200ByGroupIdAndChannelOrderByIdDesc(groupId, channel));
        Collections.reverse(latest);
        List<ChatMessage> visible = latest.stream()
                .filter(message -> canSee(message, user, access))
                .toList();
        markRead(user.id(), groupId, channel, visible);
        Map<Long, AppUser> authors = authorsOf(visible);
        return visible.stream().map(message -> toView(message, user, authors)).toList();
    }

    /** Nº de mensagens novas de outros num chat, para a notificação. */
    @Transactional(readOnly = true)
    public long unread(Long userId, Long groupId, ChatChannel channel) {
        long lastRead = reads.findByUserIdAndGroupIdAndChannel(userId, groupId, channel)
                .map(ChatRead::getLastReadId)
                .orElse(0L);
        return messages.countByGroupIdAndChannelAndStatusAndIdGreaterThanAndAuthorIdNot(
                groupId, channel, ChatMessageStatus.VISIBLE, lastRead, userId);
    }

    /** Chats dos grupos das UCs do docente (geração mais recente de cada projeto). */
    @Transactional(readOnly = true)
    public List<ChatDtos.TeacherChat> teacherChats(AuthenticatedUser user, Long courseUnitId) {
        if (!courseUnits.existsById(courseUnitId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unidade curricular não encontrada.");
        }
        if (!user.is(Role.DOCENTE) || !teachers.existsByCourseUnitIdAndTeacherId(courseUnitId, user.id())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Só podes ver os chats das tuas unidades curriculares.");
        }
        List<ChatDtos.TeacherChat> result = new ArrayList<>();
        for (GroupContext context : contexts.findByCourseUnitIdOrderByCreatedAtDescIdDesc(courseUnitId)) {
            List<StudentGroup> all = groups.findByContext_IdOrderByGenerationNumberDescGroupNumberAsc(context.getId());
            if (all.isEmpty()) {
                continue;
            }
            Integer latest = all.get(0).getGenerationNumber();
            for (StudentGroup group : all) {
                if (!group.getGenerationNumber().equals(latest)) {
                    continue;
                }
                List<String> names = members.findByGroup_IdOrderByStudent_StudentNumberAsc(group.getId()).stream()
                        .map(member -> member.getStudent().getName())
                        .toList();
                result.add(new ChatDtos.TeacherChat(group.getId(), group.getGroupNumber(), context.getId(),
                        context.getName(), names, studentsCanWrite(group.getId()),
                        unread(user.id(), group.getId(), ChatChannel.TEACHER),
                        messages.countByGroupIdAndChannelAndStatus(group.getId(), ChatChannel.TEACHER,
                                ChatMessageStatus.PENDING)));
            }
        }
        return result;
    }

    /** Ficheiro de uma mensagem que quem pede pode ver. */
    @Transactional(readOnly = true)
    public ChatDtos.File attachment(AuthenticatedUser user, Long groupId, Long messageId) {
        ChatMessage message = messages.findById(messageId)
                .filter(m -> m.getGroupId().equals(groupId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mensagem não encontrada."));
        Access access = requireChannel(user, groupId, message.getChannel());
        if (!canSee(message, user, access) || message.getAttachmentId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficheiro não encontrado.");
        }
        ChatAttachment file = attachments.findById(message.getAttachmentId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Ficheiro não encontrado."));
        return new ChatDtos.File(message.getAttachmentName(), message.getAttachmentType(), file.getData());
    }

    // ---------------------------------------------------------------------
    // Escrita
    // ---------------------------------------------------------------------

    /**
     * Envia uma mensagem (texto, ficheiro ou os dois).
     * No chat com o docente fechado, a mensagem de um aluno fica como pedido.
     */
    @Transactional
    public ChatDtos.Message send(AuthenticatedUser user, Long groupId, ChatChannel channel, String text,
                                 String fileName, String fileType, byte[] fileData) {
        return send(user, groupId, channel, text, fileName, fileType, fileData, null);
    }

    /**
     * Como {@link #send(AuthenticatedUser, Long, ChatChannel, String, String, String, byte[])},
     * podendo levar um GIF do GIPHY ({@code gifUrl}).
     * Com o chat do docente fechado, um aluno só pode ter um pedido à espera de cada vez.
     */
    @Transactional
    public ChatDtos.Message send(AuthenticatedUser user, Long groupId, ChatChannel channel, String text,
                                 String fileName, String fileType, byte[] fileData, String gifUrl) {
        Access access = requireChannel(user, groupId, channel);
        String body = text == null || text.isBlank() ? null : text.strip();
        boolean hasFile = fileData != null && fileData.length > 0;
        String gif = gifUrl == null || gifUrl.isBlank() ? null : gifUrl.strip();
        if (body == null && !hasFile && gif == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Escreve uma mensagem ou escolhe um ficheiro.");
        }
        if (gif != null && !GiphyService.isGiphyMedia(gif)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Só se podem enviar GIFs do GIPHY.");
        }
        if (body != null && body.length() > ChatMessage.MAX_TEXT) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Uma mensagem pode ter até " + ChatMessage.MAX_TEXT + " carateres.");
        }
        if (hasFile && fileData.length > ChatAttachment.MAX_BYTES) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "O ficheiro pode ter até 10 MB.");
        }

        ChatMessageStatus status = channel == ChatChannel.TEACHER && !access.teacher() && !studentsCanWrite(groupId)
                ? ChatMessageStatus.PENDING
                : ChatMessageStatus.VISIBLE;
        if (status == ChatMessageStatus.PENDING && messages.existsByGroupIdAndChannelAndAuthorIdAndStatus(
                groupId, ChatChannel.TEACHER, user.id(), ChatMessageStatus.PENDING)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Já tens um pedido à espera do docente. Só podes enviar outro quando ele o aceitar.");
        }
        ChatMessage message = new ChatMessage(groupId, channel, user.id(), status, body);
        message.setGifUrl(gif);
        if (hasFile) {
            ChatAttachment saved = attachments.save(new ChatAttachment(fileData));
            message.attach(saved.getId(), cleanName(fileName), cleanType(fileType), fileData.length);
        }
        ChatMessage saved = messages.save(message);
        // A própria mensagem nunca conta como nova para quem a escreveu.
        markRead(user.id(), groupId, channel, List.of(saved));
        return toView(saved, user, authorsOf(List.of(saved)));
    }

    /** O docente abre ou fecha o chat aos alunos. */
    @Transactional
    public ChatDtos.Overview updateSettings(AuthenticatedUser user, Long groupId, ChatDtos.Settings request) {
        Access access = access(user, groupId);
        requireTeacher(access);
        if (request == null || request.studentsCanWrite() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Indica se os alunos podem escrever.");
        }
        GroupChatSettings current = settings.findById(groupId)
                .orElseGet(() -> new GroupChatSettings(groupId, false));
        current.setStudentsCanWrite(request.studentsCanWrite());
        settings.save(current);
        return overview(user, groupId);
    }

    /** O docente aceita (a mensagem passa a aparecer a todos) ou recusa um pedido. */
    @Transactional
    public ChatDtos.Message review(AuthenticatedUser user, Long groupId, Long messageId, boolean accept) {
        Access access = access(user, groupId);
        requireTeacher(access);
        ChatMessage message = messages.findById(messageId)
                .filter(m -> m.getGroupId().equals(groupId) && m.getChannel() == ChatChannel.TEACHER)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Pedido não encontrado."));
        if (message.getStatus() != ChatMessageStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este pedido já foi respondido.");
        }
        message.setStatus(accept ? ChatMessageStatus.VISIBLE : ChatMessageStatus.REJECTED);
        messages.save(message);
        return toView(message, user, authorsOf(List.of(message)));
    }

    // ---------------------------------------------------------------------
    // Regras
    // ---------------------------------------------------------------------

    Access access(AuthenticatedUser user, Long groupId) {
        StudentGroup group = groups.findById(groupId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Grupo não encontrado."));
        GroupContext context = group.getContext();
        boolean teacher = user.is(Role.DOCENTE) && context.getCourseUnitId() != null
                && teachers.existsByCourseUnitIdAndTeacherId(context.getCourseUnitId(), user.id());
        boolean member = user.is(Role.ALUNO) && user.studentId() != null
                && members.findByGroup_IdOrderByStudent_StudentNumberAsc(groupId).stream()
                .map(GroupMember::getStudent)
                .anyMatch(student -> student.getId().equals(user.studentId()));
        if (!teacher && !member) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Não fazes parte deste grupo.");
        }
        return new Access(group, context, teacher, member);
    }

    private Access requireChannel(AuthenticatedUser user, Long groupId, ChatChannel channel) {
        Access access = access(user, groupId);
        if (!access.canUse(channel)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, channel == ChatChannel.STUDENTS
                    ? "O chat do grupo é só para os alunos do grupo."
                    : "Este grupo não tem chat com o docente.");
        }
        return access;
    }

    private static void requireTeacher(Access access) {
        if (!access.teacher()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Só o docente da UC pode fazer isto.");
        }
    }

    /** VISIBLE: todos. PENDING: o autor e o docente. REJECTED: só o autor. */
    static boolean canSee(ChatMessage message, AuthenticatedUser user, Access access) {
        return switch (message.getStatus()) {
            case VISIBLE -> true;
            case PENDING -> message.getAuthorId().equals(user.id()) || access.teacher();
            case REJECTED -> message.getAuthorId().equals(user.id());
        };
    }

    private boolean studentsCanWrite(Long groupId) {
        return settings.findById(groupId).map(GroupChatSettings::isStudentsCanWrite).orElse(false);
    }

    private long myPending(AuthenticatedUser user, Long groupId) {
        return messages.findTop200ByGroupIdAndChannelOrderByIdDesc(groupId, ChatChannel.TEACHER).stream()
                .filter(m -> m.getStatus() == ChatMessageStatus.PENDING && m.getAuthorId().equals(user.id()))
                .count();
    }

    private void markRead(Long userId, Long groupId, ChatChannel channel, List<ChatMessage> seen) {
        long last = seen.stream()
                .filter(m -> m.getStatus() == ChatMessageStatus.VISIBLE)
                .mapToLong(ChatMessage::getId)
                .max()
                .orElse(0L);
        if (last == 0L) {
            return;
        }
        ChatRead read = reads.findByUserIdAndGroupIdAndChannel(userId, groupId, channel)
                .orElseGet(() -> new ChatRead(userId, groupId, channel, 0L));
        if (last > read.getLastReadId()) {
            read.setLastReadId(last);
            reads.save(read);
        }
    }

    private Map<Long, AppUser> authorsOf(List<ChatMessage> list) {
        Set<Long> ids = list.stream().map(ChatMessage::getAuthorId).collect(Collectors.toSet());
        return users.findAllById(ids).stream().collect(Collectors.toMap(AppUser::getId, Function.identity()));
    }

    private static ChatDtos.Message toView(ChatMessage message, AuthenticatedUser user, Map<Long, AppUser> authors) {
        AppUser author = authors.get(message.getAuthorId());
        ChatDtos.Attachment attachment = message.getAttachmentId() == null
                ? null
                : new ChatDtos.Attachment(message.getAttachmentName(), message.getAttachmentType(),
                        message.getAttachmentSize() == null ? 0 : message.getAttachmentSize(),
                        isImage(message.getAttachmentType()));
        return new ChatDtos.Message(message.getId(), message.getChannel(), message.getAuthorId(),
                author == null ? "Utilizador removido" : author.getDisplayName(),
                author != null && author.getRole() == Role.DOCENTE,
                message.getAuthorId().equals(user.id()), message.getStatus(), message.getBody(),
                message.getCreatedAt(), attachment, message.getGifUrl());
    }

    /** Só o nome do ficheiro, sem pastas, no máximo 255 carateres. */
    static String cleanName(String name) {
        String base = name == null || name.isBlank() ? "ficheiro" : name.replace('\\', '/');
        base = base.substring(base.lastIndexOf('/') + 1).strip();
        if (base.isEmpty()) {
            base = "ficheiro";
        }
        return base.length() > 255 ? base.substring(base.length() - 255) : base;
    }

    static String cleanType(String type) {
        if (type == null || type.isBlank() || type.length() > 255) {
            return "application/octet-stream";
        }
        return type.toLowerCase(Locale.ROOT).strip();
    }
}
