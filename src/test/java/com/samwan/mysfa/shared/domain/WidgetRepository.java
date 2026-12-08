package com.samwan.mysfa.shared.domain;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface WidgetRepository extends JpaRepository<Widget, UUID> {
}
