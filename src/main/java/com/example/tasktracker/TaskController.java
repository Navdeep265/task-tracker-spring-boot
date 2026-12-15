package com.example.tasktracker;

import jakarta.validation.Valid;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static com.example.tasktracker.Dtos.*;

@RestController
@RequestMapping("/api/tasks")
public class TaskController {
    private static final Set<String> SORT_FIELDS = Set.of("id", "title", "dueDate", "createdAt", "updatedAt", "status");
    private final TaskService tasks;
    public TaskController(TaskService tasks) { this.tasks = tasks; }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public TaskView create(@AuthenticationPrincipal Long user, @Valid @RequestBody TaskInput input) { return tasks.create(user, input); }
    @GetMapping
    public PageView<TaskView> list(@AuthenticationPrincipal Long user, @RequestParam(required = false) TaskStatus status,
            @RequestParam(required = false) String search, @RequestParam(required = false) Long teamId,
            @RequestParam(defaultValue = "false") boolean assignedToMe, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {
        return tasks.list(user, status, search, teamId, assignedToMe, Pagination.of(page, size, sortBy, direction, SORT_FIELDS));
    }
    @GetMapping("/{id}")
    public TaskView get(@AuthenticationPrincipal Long user, @PathVariable Long id) { return tasks.get(user, id); }
    @PutMapping("/{id}")
    public TaskView update(@AuthenticationPrincipal Long user, @PathVariable Long id, @Valid @RequestBody TaskUpdate input) { return tasks.update(user, id, input); }
    @PatchMapping("/{id}/status")
    public TaskView status(@AuthenticationPrincipal Long user, @PathVariable Long id, @Valid @RequestBody StatusInput input) { return tasks.status(user, id, input); }
    @PatchMapping("/{id}/assignee")
    public TaskView assign(@AuthenticationPrincipal Long user, @PathVariable Long id, @Valid @RequestBody AssignInput input) { return tasks.assign(user, id, input); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal Long user, @PathVariable Long id) { tasks.delete(user, id); }
}
