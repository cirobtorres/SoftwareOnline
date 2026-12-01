package br.com.softwareonline.store.service.license;

import br.com.softwareonline.store.config.AuthProperties;
import br.com.softwareonline.store.domain.PurchaseOrder;
import br.com.softwareonline.store.domain.User;
import br.com.softwareonline.store.event.AuthEmailEvent;
import br.com.softwareonline.store.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A paid order without stock (AWAITING_STOCK) warns every active admin by e-mail (SPEC §8.4),
 * through the admin e-mail channel (auth.emails, type STOCK_ALERT), after the commit.
 */
@Component
public class StockAlertNotifier {
    private static final Logger log = LoggerFactory.getLogger(StockAlertNotifier.class);

    private final UserRepository users;
    private final ApplicationEventPublisher events;
    private final String keysPageUrl;
    private final Clock clock;

    public StockAlertNotifier(UserRepository users, ApplicationEventPublisher events, AuthProperties properties, Clock clock) {
        this.users = users;
        this.events = events;
        String base = properties.frontendUrl() == null ? "" : properties.frontendUrl().trim();
        this.keysPageUrl = (base.endsWith("/") ? base.substring(0, base.length() - 1) : base) + "/admin/chaves";
        this.clock = clock;
    }

    /** @param missing product title -> units without key */
    public void orderAwaitingStock(PurchaseOrder order, Map<String, Integer> missing) {
        String reference = order.getPublicToken().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        String summary = missing.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue() + (entry.getValue() == 1 ? " chave" : " chaves"))
                .sorted()
                .collect(Collectors.joining("; "));
        Map<String, String> details = Map.of("orderReference", reference, "missing", summary);

        int sent = 0;
        for (User admin : users.findActiveAdmins()) {
            events.publishEvent(AuthEmailEvent.of(AuthEmailEvent.Type.STOCK_ALERT, admin.getEmail(), keysPageUrl, null, clock.instant(), details));
            sent++;
        }
        log.warn("Order {} is AWAITING_STOCK ({}); {} admin(s) warned", order.getId(), summary, sent);
    }
}
