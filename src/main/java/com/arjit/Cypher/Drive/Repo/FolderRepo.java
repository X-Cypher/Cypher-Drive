package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FolderEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface FolderRepo extends JpaRepository<FolderEntity, Long> {
    List<FolderEntity> findByParentIdOrderByNameAsc(long parentId);

    @Query(value = "select * from folders where id = :id for update", nativeQuery = true)
    Optional<FolderEntity> findForUpdate(@Param("id") Long id);

    @Query(value = "select * from folders where parent_id = :parentId order by id for update", nativeQuery = true)
    List<FolderEntity> findChildrenForUpdate(@Param("parentId") long parentId);
}
