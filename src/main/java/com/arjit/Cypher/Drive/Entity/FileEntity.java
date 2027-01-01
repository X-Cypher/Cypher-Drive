package com.arjit.Cypher.Drive.Entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.time.LocalDateTime;

@Entity
@Table(name = "files", indexes = @Index(name = "idx_files_parent_id", columnList = "parent_id"))
@Data
@AllArgsConstructor
@NoArgsConstructor
public class FileEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    Long id;

    String name;

    String path;

    String type;

    Long size;

    Long parentId;

    LocalDateTime createdAt;

}
