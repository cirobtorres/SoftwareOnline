package br.com.softwareonline.store.service;

import br.com.softwareonline.store.exception.InvalidPeriodException;
import br.com.softwareonline.store.exception.OrderNotFoundException;
import br.com.softwareonline.store.repository.PurchaseOrderRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminOrderServiceTest {

    @Mock
    PurchaseOrderRepository orders;

    @InjectMocks
    AdminOrderService service;

    @Test
    void rejectsPeriodWithFromAfterTo() {
        assertThatThrownBy(() -> service.list(null, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 1), 0, 20))
                .isInstanceOf(InvalidPeriodException.class);
        verifyNoInteractions(orders);
    }

    @Test
    void periodDaysAreBrasiliaCalendarDaysWithInclusiveEnd() {
        // 2026-11-24 00:00 in Brasília (UTC-3) = 03:00Z; the end is exclusive at the next midnight
        assertThat(AdminOrderService.startOf(LocalDate.of(2026, 11, 24))).isEqualTo(Instant.parse("2026-11-24T03:00:00Z"));
        assertThat(AdminOrderService.startOfNextDay(LocalDate.of(2026, 11, 24))).isEqualTo(Instant.parse("2026-11-25T03:00:00Z"));
        assertThat(AdminOrderService.startOf(null)).isNull();
        assertThat(AdminOrderService.startOfNextDay(null)).isNull();
    }

    @Test
    @SuppressWarnings("unchecked")
    void listsNewestFirstWithClampedSize() {
        when(orders.findAll(any(Specification.class), any(Pageable.class))).thenReturn(Page.empty());

        service.list(null, null, null, 2, 0);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(orders).findAll(any(Specification.class), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isEqualTo(2);
        assertThat(pageable.getValue().getPageSize()).isEqualTo(1);
        assertThat(pageable.getValue().getSort().getOrderFor("createdAt").getDirection()).isEqualTo(Sort.Direction.DESC);
    }

    @Test
    void unknownOrderIsNotFound() {
        UUID id = UUID.randomUUID();
        when(orders.findWithItemsById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.get(id)).isInstanceOf(OrderNotFoundException.class);
    }
}
