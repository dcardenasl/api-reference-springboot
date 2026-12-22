package com.dcardenasl.apireference.user;

import com.dcardenasl.apireference.audit.AuditEntityType;
import com.dcardenasl.apireference.audit.AuditService;
import com.dcardenasl.apireference.auth.SessionRevoker;
import com.dcardenasl.apireference.common.error.ApiException;
import com.dcardenasl.apireference.common.error.FieldError;
import com.dcardenasl.apireference.common.web.ListQuery;
import jakarta.persistence.criteria.Predicate;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * User management and the own profile (Annex A.6). Every write audits itself in the same transaction (SB-D08);
 * deactivating, deleting or changing the password of a user revokes all their refresh tokens.
 */
@Service
public class UserService {

    /** Sorts accepted by {@code listUsers}. */
    public static final Set<String> SORT_FIELDS = Set.of("email", "name", "created_at");

    public static final String DEFAULT_SORT = "-created_at";

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final AuditService audit;
    private final SessionRevoker sessions;
    private final Clock clock;

    public UserService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            AuditService audit,
            SessionRevoker sessions,
            Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.audit = audit;
        this.sessions = sessions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<UserView> list(ListQuery query, UserFilter filter) {
        return users.findAll(matching(query, filter), query.pageable()).map(UserView::of);
    }

    @Transactional(readOnly = true)
    public UserView get(UUID id) {
        return UserView.of(find(id));
    }

    @Transactional
    public UserView create(UUID actorId, UserRequests.Create request) {
        requireFreeEmail(request.email(), null);
        Role role = request.role() == null ? Role.USER : request.role();
        User user = new User(
                request.email(), request.name(), passwordEncoder.encode(request.password()), role, clock.instant());
        save(user);
        audit.recordCreate(actorId, AuditEntityType.USER, user.getId(), snapshot(user));
        return UserView.of(user);
    }

    @Transactional
    public UserView update(UUID actorId, UUID id, UserRequests.Update request) {
        boolean leavesAdmins = request.role() == Role.USER || Boolean.FALSE.equals(request.active());
        List<User> admins = leavesAdmins ? users.lockActiveAdmins() : List.of();
        User user = find(id);
        boolean self = user.getId().equals(actorId);
        if (self && (request.role() == Role.USER || Boolean.FALSE.equals(request.active()))) {
            throw ApiException.conflict("An admin cannot demote or deactivate their own account.");
        }
        if (leavesAdmins) {
            requireAnotherAdmin(admins, user);
        }
        if (request.email() != null) {
            requireFreeEmail(request.email(), user.getId());
        }
        Map<String, Object> before = snapshot(user);
        if (request.email() != null) {
            user.changeEmail(request.email());
        }
        if (request.name() != null) {
            user.changeName(request.name());
        }
        if (request.role() != null) {
            user.changeRole(request.role());
        }
        if (request.active() != null) {
            user.changeActive(request.active());
        }
        if (request.password() != null) {
            user.changePasswordHash(passwordEncoder.encode(request.password()));
        }
        user.touch(clock.instant());
        save(user);
        Map<String, Object> after = snapshot(user);
        UserView view = UserView.of(user);
        audit.recordUpdate(actorId, AuditEntityType.USER, id, before, after);
        if (request.password() != null || Boolean.FALSE.equals(request.active())) {
            sessions.revokeAll(id);
        }
        return view;
    }

    @Transactional
    public void delete(UUID actorId, UUID id) {
        List<User> admins = users.lockActiveAdmins();
        User user = find(id);
        if (user.getId().equals(actorId)) {
            throw ApiException.conflict("An admin cannot delete their own account.");
        }
        requireAnotherAdmin(admins, user);
        Map<String, Object> deleted = snapshot(user);
        sessions.revokeAll(id);
        users.deleteById(id);
        audit.recordDelete(actorId, AuditEntityType.USER, id, deleted);
    }

    /**
     * 409 when the target is an active admin and no other active admin would remain. The admins were locked FOR UPDATE
     * and read after the lock, so a concurrent demotion that committed first is already counted.
     */
    private static void requireAnotherAdmin(List<User> lockedAdmins, User target) {
        boolean targetIsActiveAdmin = target.getRole() == Role.ADMIN && target.isActive();
        if (targetIsActiveAdmin
                && lockedAdmins.stream().noneMatch(a -> !a.getId().equals(target.getId()))) {
            throw ApiException.conflict("The last active admin cannot be demoted, deactivated or deleted.");
        }
    }

    /** The user of the access token; a token whose user no longer exists is a 401. */
    @Transactional(readOnly = true)
    public UserView me(UUID userId) {
        return UserView.of(findCurrent(userId));
    }

    @Transactional
    public UserView updateMe(UUID userId, UserRequests.SelfUpdate request) {
        User user = findCurrent(userId);
        Map<String, Object> before = snapshot(user);
        boolean passwordChanged = request.newPassword() != null;
        if (passwordChanged) {
            if (!passwordMatches(request.currentPassword(), user.getPasswordHash())) {
                throw ApiException.validation("current_password", FieldError.INVALID_VALUE);
            }
            user.changePasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        if (request.name() != null) {
            user.changeName(request.name());
        }
        user.touch(clock.instant());
        save(user);
        Map<String, Object> after = snapshot(user);
        UserView view = UserView.of(user);
        audit.recordUpdate(userId, AuditEntityType.USER, userId, before, after);
        if (passwordChanged) {
            sessions.revokeAll(userId);
        }
        return view;
    }

    private boolean passwordMatches(String password, String hash) {
        try {
            return password != null && passwordEncoder.matches(password, hash);
        } catch (IllegalArgumentException tooLongForBcrypt) {
            return false;
        }
    }

    /** For the auth feature: the user with this email, ignoring case. Joins the caller's transaction. */
    @Transactional(readOnly = true)
    public Optional<User> findByEmail(String email) {
        return users.findByEmailIgnoreCase(email);
    }

    /** For the auth feature: the user with this id, if any. Joins the caller's transaction. */
    @Transactional(readOnly = true)
    public Optional<User> findById(UUID id) {
        return users.findById(id);
    }

    /** For the startup admin: whether there is any user at all. */
    public boolean hasUsers() {
        return users.count() > 0;
    }

    /** For the startup admin: writes the user now, with no audit entry and no transaction of its own. */
    public void insertInitial(User user) {
        users.saveAndFlush(user);
    }

    private User find(UUID id) {
        return users.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    }

    private User findCurrent(UUID id) {
        return users.findById(id).orElseThrow(() -> new BadCredentialsException("The user no longer exists."));
    }

    /** 409 when another user already has the email, ignoring case. */
    private void requireFreeEmail(String email, UUID owner) {
        users.findByEmailIgnoreCase(email).ifPresent(existing -> {
            if (!existing.getId().equals(owner)) {
                throw emailTaken();
            }
        });
    }

    /** Writes now so that a race on the unique email index surfaces here as a 409 and not at commit. */
    private void save(User user) {
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw emailTaken();
        }
    }

    private static ApiException emailTaken() {
        return ApiException.conflict("A user with this email already exists.");
    }

    /** The fields of a user as the audit trail records them: API names, no password and no hash. */
    private static Map<String, Object> snapshot(User user) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("id", user.getId().toString());
        fields.put("email", user.getEmail());
        fields.put("name", user.getName());
        fields.put("role", user.getRole().value());
        fields.put("active", user.isActive());
        fields.put("created_at", user.getCreatedAt().toString());
        fields.put("updated_at", user.getUpdatedAt().toString());
        return fields;
    }

    private static Specification<User> matching(ListQuery query, UserFilter filter) {
        String pattern = query.likePattern();
        return (root, cq, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (filter.role() != null) {
                all.add(cb.equal(root.get("role"), filter.role()));
            }
            if (filter.active() != null) {
                all.add(cb.equal(root.get("active"), filter.active()));
            }
            if (pattern != null) {
                all.add(cb.or(
                        cb.like(cb.lower(root.get("email")), pattern, '\\'),
                        cb.like(cb.lower(root.get("name")), pattern, '\\')));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }
}
