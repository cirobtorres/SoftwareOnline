package br.com.softwareonline.store.repository;

import br.com.softwareonline.store.domain.Cart;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface CartRepository extends JpaRepository<Cart, UUID> {

    // Só leitura: traz carrinho, itens e produtos numa query só
    @Query("""
            select c from Cart c
            left join fetch c.items i
            left join fetch i.product
            where c.id = :id
            """)
    Optional<Cart> findWithItemsById(@Param("id") UUID id);

    // Trava a linha do carrinho: dois cliques/requests simultâneos são processados um por vez.
    // Sem fetch join de propósito: o Postgres não permite FOR UPDATE com LEFT JOIN
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c where c.id = :id")
    Optional<Cart> findByIdForUpdate(@Param("id") UUID id);
}
