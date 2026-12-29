package io.github.aldepe.taverna.identity.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

/** Each change only writes its own column, so that a new name cannot bring back an old password. */
interface AccountJpaRepository extends JpaRepository<AccountEntity, UUID> {

    Optional<AccountEntity> findByEmail(String email);

    @Query("select a.passwordHash from AccountEntity a where a.id = :id")
    Optional<String> findPasswordHash(UUID id);

    @Query("select a.id as id, a.name as name from AccountEntity a where a.id in :ids")
    List<Name> findNames(Collection<UUID> ids);

    @Modifying(clearAutomatically = true)
    @Query("update AccountEntity a set a.name = :name where a.id = :id")
    void rename(UUID id, String name);

    @Modifying(clearAutomatically = true)
    @Query("update AccountEntity a set a.passwordHash = :passwordHash where a.id = :id")
    void changePasswordHash(UUID id, String passwordHash);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from AccountEntity a where a.id = :id")
    void deleteDirectly(UUID id);

    @Modifying
    @Query(value = "lock table account in share row exclusive mode", nativeQuery = true)
    void lockTable();

    interface Name {

        UUID getId();

        String getName();
    }
}
