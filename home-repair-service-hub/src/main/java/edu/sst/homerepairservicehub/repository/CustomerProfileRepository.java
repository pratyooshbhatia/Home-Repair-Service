package edu.sst.homerepairservicehub.repository;

import edu.sst.homerepairservicehub.entity.CustomerProfile;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CustomerProfileRepository extends JpaRepository<CustomerProfile, Long> {

    Optional<CustomerProfile> findByEmailIgnoreCase(String email);

    @Query("select distinct p from CustomerProfile p join p.tags t where lower(t) = lower(:tag)")
    List<CustomerProfile> findDistinctByTag(@Param("tag") String tag);
}
