package com.example.tasktracker;

import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.example.tasktracker.Dtos.*;

@Service
public class TeamService {
    private final TeamRepository teams;
    private final TeamMemberRepository members;
    private final InvitationRepository invitations;
    private final AppUserRepository users;

    public TeamService(TeamRepository teams, TeamMemberRepository members, InvitationRepository invitations, AppUserRepository users) {
        this.teams = teams; this.members = members; this.invitations = invitations; this.users = users;
    }

    @Transactional
    public TeamView create(Long user, TeamInput input) {
        Team team = new Team(); team.name = input.name().strip(); team.description = input.description(); team.ownerId = user;
        teams.save(team); addMember(team.id, user); return TeamView.of(team);
    }

    @Transactional(readOnly = true)
    public List<TeamView> list(Long user) {
        return teams.findAllById(teamIds(user)).stream().map(TeamView::of).toList();
    }

    @Transactional(readOnly = true)
    public TeamView get(Long user, Long teamId) { requireMember(teamId, user); return TeamView.of(findTeam(teamId)); }

    @Transactional(readOnly = true)
    public List<UserView> members(Long user, Long teamId) {
        requireMember(teamId, user);
        return users.findAllById(members.findByTeamId(teamId).stream().map(m -> m.userId).toList())
                .stream().map(UserView::of).toList();
    }

    @Transactional
    public InviteView invite(Long user, Long teamId, InviteInput input) {
        Team team = findTeam(teamId);
        if (!Objects.equals(team.ownerId, user)) throw ApiException.forbidden();
        String email = AuthService.normalizeEmail(input.email());
        if (users.findByEmail(email).filter(u -> members.existsByTeamIdAndUserId(teamId, u.id)).isPresent())
            throw ApiException.conflict("User is already a team member");
        var existing = invitations.findByTeamIdAndEmail(teamId, email);
        if (existing.isPresent()) return InviteView.of(existing.get());
        Invitation invitation = new Invitation(); invitation.teamId = teamId; invitation.email = email;
        invitation.status = InvitationStatus.PENDING; return InviteView.of(invitations.saveAndFlush(invitation));
    }

    @Transactional(readOnly = true)
    public List<InviteView> received(Long user) {
        return invitations.findByEmailAndStatus(findUser(user).email, InvitationStatus.PENDING).stream().map(InviteView::of).toList();
    }

    @Transactional
    public TeamView accept(Long user, Long invitationId) {
        Invitation i = invitations.lockById(invitationId).orElseThrow(() -> ApiException.notFound("Invitation"));
        if (!i.email.equals(findUser(user).email)) throw ApiException.forbidden();
        if (!members.existsByTeamIdAndUserId(i.teamId, user)) addMember(i.teamId, user);
        i.status = InvitationStatus.ACCEPTED; return TeamView.of(findTeam(i.teamId));
    }

    // Called from transactional task operations as well as team endpoints.
    void requireMember(Long teamId, Long user) {
        if (!members.existsByTeamIdAndUserId(teamId, user)) throw ApiException.forbidden();
    }
    boolean isOwner(Long teamId, Long user) { return teamId != null && Objects.equals(findTeam(teamId).ownerId, user); }
    List<Long> teamIds(Long user) { return members.findByUserId(user).stream().map(m -> m.teamId).toList(); }
    private Team findTeam(Long id) { return teams.findById(id).orElseThrow(() -> ApiException.notFound("Team")); }
    private AppUser findUser(Long id) { return users.findById(id).orElseThrow(() -> ApiException.notFound("User")); }
    private void addMember(Long teamId, Long user) { TeamMember m = new TeamMember(); m.teamId = teamId; m.userId = user; members.save(m); }
}
