package br.com.softwareonline.store.service;

import br.com.softwareonline.store.domain.OrderStatus;
import br.com.softwareonline.store.dto.admin.AdminOrderDetailResponse;
import br.com.softwareonline.store.dto.admin.AdminOrderSummaryResponse;
import br.com.softwareonline.store.dto.admin.PageResponse;
import br.com.softwareonline.store.exception.InvalidPeriodException;
import br.com.softwareonline.store.exception.OrderNotFoundException;
import br.com.softwareonline.store.repository.OrderSpecifications;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/** Vendas no painel: somente leitura. */
@Service
public class AdminOrderService {
    /** Dias do filtro de período são dias do calendário da loja (horário de Brasília). */
    public static final ZoneId STORE_ZONE = ZoneId.of("America/Sao_Paulo");

    private final PurchaseOrderRepository orders;

    public AdminOrderService(PurchaseOrderRepository orders) {
        this.orders = orders;
    }

    /**
     * @param from primeiro dia, inclusive (null = sem limite)
     * @param to   último dia, inclusive (null = sem limite)
     */
    @Transactional(readOnly = true)
    public PageResponse<AdminOrderSummaryResponse> list(OrderStatus status, LocalDate from, LocalDate to, int page, int size) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidPeriodException();
        }
        PageRequest pageable = PageRequest.of(
                Math.max(page, 0),
                AdminProductService.clampSize(size),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));

        return PageResponse.from(
                orders.findAll(OrderSpecifications.adminFilter(status, startOf(from), startOfNextDay(to)), pageable),
                AdminOrderSummaryResponse::from);
    }

    @Transactional(readOnly = true)
    public AdminOrderDetailResponse get(UUID id) {
        return orders.findWithItemsById(id)
                .map(AdminOrderDetailResponse::from)
                .orElseThrow(() -> new OrderNotFoundException(id.toString()));
    }

    static Instant startOf(LocalDate day) {
        return day == null ? null : day.atStartOfDay(STORE_ZONE).toInstant();
    }

    static Instant startOfNextDay(LocalDate day) {
        return day == null ? null : day.plusDays(1).atStartOfDay(STORE_ZONE).toInstant();
    }
}
