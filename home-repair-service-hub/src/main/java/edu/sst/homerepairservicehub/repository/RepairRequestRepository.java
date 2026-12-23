package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.RepairRequest;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RepairRequestRepository extends JpaRepository<RepairRequest, Long> {

    @Query("select distinct r from RepairRequest r join r.tags t where lower(t) = lower(:tag)")
    List<RepairRequest> findDistinctByTag(@Param("tag") String tag);

    List<RepairRequest> findByOwner_Id(Long ownerId);
}
