package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface FileRepo extends JpaRepository<FileEntity,Long> {
    List<FileEntity> findByParentId(Long parentId);
}
