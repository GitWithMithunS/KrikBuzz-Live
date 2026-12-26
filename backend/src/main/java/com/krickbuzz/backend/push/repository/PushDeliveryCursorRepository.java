package com.krickbuzz.backend.push.repository;

import com.krickbuzz.backend.push.entity.PushDeliveryCursor;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PushDeliveryCursorRepository extends JpaRepository<PushDeliveryCursor, String> {}
