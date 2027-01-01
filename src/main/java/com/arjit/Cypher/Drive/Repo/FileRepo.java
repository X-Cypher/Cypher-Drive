package com.arjit.Cypher.Drive.Repo;

import com.arjit.Cypher.Drive.Entity.FileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FileRepo extends JpaRepository<FileEntity,Long> {
    List<FileEntity> findByParentId(Long parentId);

    @Query(value = "select * from files where id = :id for update", nativeQuery = true)
    Optional<FileEntity> findForUpdate(@Param("id") Long id);

    @Query(value = "select * from files where parent_id in :folderIds for update", nativeQuery = true)
    List<FileEntity> findForUpdateInFolders(@Param("folderIds") List<Long> folderIds);
}
