package cl.duoc.streetwear_backend.repositories;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import cl.duoc.streetwear_backend.models.PurchaseOrder;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {

    @EntityGraph(attributePaths = {"items", "user"})
    List<PurchaseOrder> findAllByOrderByIdDesc();

    @EntityGraph(attributePaths = {"items", "user"})
    List<PurchaseOrder> findByUser_IdOrderByIdDesc(Long userId);

    @Override
    @EntityGraph(attributePaths = {"items", "user"})
    Optional<PurchaseOrder> findById(Long id);
}
