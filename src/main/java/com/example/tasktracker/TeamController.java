package com.example.tasktracker;

import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import static com.example.tasktracker.Dtos.*;

@RestController
@RequestMapping("/api")
public class TeamController {
    private final TeamService teams;
    public TeamController(TeamService teams) { this.teams = teams; }

    @PostMapping("/teams") @ResponseStatus(HttpStatus.CREATED)
    public TeamView create(@AuthenticationPrincipal Long user, @Valid @RequestBody TeamInput input) { return teams.create(user, input); }
    @GetMapping("/teams")
    public List<TeamView> list(@AuthenticationPrincipal Long user) { return teams.list(user); }
    @GetMapping("/teams/{id}")
    public TeamView get(@AuthenticationPrincipal Long user, @PathVariable Long id) { return teams.get(user, id); }
    @GetMapping("/teams/{id}/members")
    public List<UserView> members(@AuthenticationPrincipal Long user, @PathVariable Long id) { return teams.members(user, id); }
    @PostMapping("/teams/{id}/invitations")
    public InviteView invite(@AuthenticationPrincipal Long user, @PathVariable Long id, @Valid @RequestBody InviteInput input) { return teams.invite(user, id, input); }
    @GetMapping("/invitations/me")
    public List<InviteView> received(@AuthenticationPrincipal Long user) { return teams.received(user); }
    @PostMapping("/invitations/{id}/accept")
    public TeamView accept(@AuthenticationPrincipal Long user, @PathVariable Long id) { return teams.accept(user, id); }
}
