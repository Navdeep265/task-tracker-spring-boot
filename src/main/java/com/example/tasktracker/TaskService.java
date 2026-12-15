package com.example.tasktracker;

import jakarta.persistence.criteria.Predicate;
import java.time.Instant;
import java.util.*;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.example.tasktracker.Dtos.*;

@Service
public class TaskService {
    private final TaskRepository tasks;
    private final TeamService teams;
    public TaskService(TaskRepository tasks, TeamService teams) { this.tasks = tasks; this.teams = teams; }

    @Transactional
    public TaskView create(Long user, TaskInput input) {
        Long assignee = input.assigneeId() == null ? user : input.assigneeId();
        if (input.teamId() != null) teams.requireMember(input.teamId(), user);
        validateAssignee(input.teamId(), user, assignee);
        Task t = new Task(); t.title = input.title().strip(); t.description = input.description(); t.dueDate = input.dueDate();
        t.teamId = input.teamId(); t.creatorId = user; t.assigneeId = assignee; t.status = TaskStatus.OPEN;
        t.createdAt = t.updatedAt = Instant.now(); return TaskView.of(tasks.save(t));
    }

    @Transactional(readOnly = true)
    public PageView<TaskView> list(Long user, TaskStatus status, String search, Long teamId, boolean assignedToMe, Pageable pageable) {
        if (teamId != null) teams.requireMember(teamId, user);
        if (search != null && search.length() > 200) throw ApiException.bad("Search text must be at most 200 characters");
        List<Long> memberships = teams.teamIds(user);
        Specification<Task> spec = (root, query, cb) -> {
            Predicate personal = cb.and(cb.isNull(root.get("teamId")), cb.equal(root.get("creatorId"), user));
            Predicate visible = memberships.isEmpty() ? personal : cb.or(personal, root.get("teamId").in(memberships));
            List<Predicate> predicates = new ArrayList<>(); predicates.add(visible);
            if (status != null) predicates.add(cb.equal(root.get("status"), status));
            if (teamId != null) predicates.add(cb.equal(root.get("teamId"), teamId));
            if (assignedToMe) predicates.add(cb.equal(root.get("assigneeId"), user));
            if (search != null && !search.isBlank()) {
                // Escape LIKE wildcards so a user's search is literal, not a pattern.
                String term = "%" + search.strip().toLowerCase(Locale.ROOT).replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
                predicates.add(cb.or(cb.like(cb.lower(root.get("title")), term, '!'), cb.like(cb.lower(root.get("description")), term, '!')));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
        return PageView.of(tasks.findAll(spec, pageable).map(TaskView::of));
    }

    @Transactional(readOnly = true)
    public TaskView get(Long user, Long taskId) { return TaskView.of(visibleTask(user, taskId)); }

    @Transactional
    public TaskView update(Long user, Long taskId, TaskUpdate input) {
        Task t = visibleTask(user, taskId); requireManager(t, user);
        t.title = input.title().strip(); t.description = input.description(); t.dueDate = input.dueDate(); t.status = input.status();
        t.updatedAt = Instant.now(); return TaskView.of(t);
    }

    @Transactional
    public TaskView status(Long user, Long taskId, StatusInput input) {
        Task t = visibleTask(user, taskId);
        if (!Objects.equals(t.assigneeId, user)) requireManager(t, user);
        t.status = input.status(); t.updatedAt = Instant.now(); return TaskView.of(t);
    }

    @Transactional
    public TaskView assign(Long user, Long taskId, AssignInput input) {
        Task t = visibleTask(user, taskId); requireManager(t, user);
        validateAssignee(t.teamId, t.creatorId, input.assigneeId());
        t.assigneeId = input.assigneeId(); t.updatedAt = Instant.now(); return TaskView.of(t);
    }

    @Transactional
    public void delete(Long user, Long taskId) { Task t = visibleTask(user, taskId); requireManager(t, user); tasks.delete(t); }

    Task visibleTask(Long user, Long taskId) {
        Task t = tasks.findById(taskId).orElseThrow(() -> ApiException.notFound("Task"));
        if (t.teamId != null) teams.requireMember(t.teamId, user);
        else if (!Objects.equals(t.creatorId, user)) throw ApiException.forbidden();
        return t;
    }

    private void requireManager(Task t, Long user) {
        if (!Objects.equals(t.creatorId, user) && !teams.isOwner(t.teamId, user)) throw ApiException.forbidden();
    }
    private void validateAssignee(Long teamId, Long creator, Long assignee) {
        if (teamId == null) {
            if (!Objects.equals(creator, assignee)) throw ApiException.bad("Personal tasks can only be assigned to their creator");
        } else teams.requireMember(teamId, assignee);
    }
}
