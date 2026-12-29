package io.github.aldepe.taverna.tabletop.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface CombatJpaRepository extends JpaRepository<CombatEntity, UUID> {}
