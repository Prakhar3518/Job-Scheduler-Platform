package com.platform.worker.repository;

import com.platform.common.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

/** Reference-only in worker-service — used solely via getReferenceById() to
 *  attach a lazy proxy to a Worker/Job's parent association without an
 *  actual SELECT, never for querying project data (that's api-server's job). */
public interface ProjectRepository extends JpaRepository<Project, Long> {
}
