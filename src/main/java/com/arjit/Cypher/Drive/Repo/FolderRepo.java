package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FolderEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FolderRepo extends JpaRepository<FolderEntity, Long> {
    List<FolderEntity> findByParentIdOrderByNameAsc(long parentId);
    boolean existsByParentIdAndName(long parentId, String name);
}
