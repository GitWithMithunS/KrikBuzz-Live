package com.krickbuzz.backend.push.repository;

import java.util.List;
import java.util.UUID;
import com.krickbuzz.backend.push.entity.PushSubscription;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, String> {
    List<PushSubscription> findAllByUserId(UUID userId);
}
