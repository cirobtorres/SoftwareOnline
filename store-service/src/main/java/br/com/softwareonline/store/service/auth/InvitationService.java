package br.com.softwareonline.store.service.auth;

import br.com.softwareonline.store.domain.TokenPurpose;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.dto.auth.InvitationResponse;
import br.com.softwareonline.store.event.AuthEmailEvent;
import br.com.softwareonline.store.exception.EmailTakenException;
import br.com.softwareonline.store.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/** The only way a new ADMIN is born (SPEC §5.2): the SUPER_ADMIN invites by e-mail. Invitees are always ADMIN. */
@Service
public class InvitationService {
    private static final Logger log = LoggerFactory.getLogger(InvitationService.class);

    private final UserRepository users;
    private final OneTimeTokenService oneTimeTokens;
    private final ApplicationEventPublisher events;
    private final AuthLinks links;
    private final Clock clock;

    public InvitationService(
            UserRepository users,
            OneTimeTokenService oneTimeTokens,
            ApplicationEventPublisher events,
            AuthLinks links,
            Clock clock
    ) {
        this.users = users;
        this.oneTimeTokens = oneTimeTokens;
        this.events = events;
        this.links = links;
        this.clock = clock;
    }

    /** Creates the user (enabled, no usable password, e-mail not verified) + ADMIN_INVITE (48 h). */
    @Transactional
    public InvitationResponse invite(String rawEmail, UUID invitedBy) {
        String email = User.normalizeEmail(rawEmail);
        if (users.findByEmail(email).isPresent()) {
            throw new EmailTakenException();
        }

        Instant now = clock.instant();
        User user;
        try {
            user = users.saveAndFlush(User.invited(email, now));
        } catch (DataIntegrityViolationException e) {
            throw new EmailTakenException(); // invited at the same time by someone else
        }

        OneTimeTokenService.IssuedOneTimeToken token = oneTimeTokens.issue(user.getId(), TokenPurpose.ADMIN_INVITE);
        events.publishEvent(AuthEmailEvent.of(AuthEmailEvent.Type.ADMIN_INVITE, email, links.invite(token.value()), token.expiresAt(), now));
        log.info("Admin invited: user={} by={}", user.getId(), invitedBy);
        return new InvitationResponse(user.getId(), email, token.expiresAt());
    }
}
