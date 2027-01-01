package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepo extends JpaRepository<FileEntity,Long> {
    List<FileEntity> findByParentId(Long parentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select file from FileEntity file where file.id = :id")
    Optional<FileEntity> findForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select file from FileEntity file where file.parentId in :folderIds")
    List<FileEntity> findForUpdateInFolders(@Param("folderIds") List<Long> folderIds);
}
