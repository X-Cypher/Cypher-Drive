package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FolderEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FolderRepo extends JpaRepository<FolderEntity, Long> {
    List<FolderEntity> findByParentIdOrderByNameAsc(long parentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select folder from FolderEntity folder where folder.id = :id")
    Optional<FolderEntity> findForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select folder from FolderEntity folder where folder.parentId = :parentId order by folder.id")
    List<FolderEntity> findChildrenForUpdate(@Param("parentId") long parentId);
}
