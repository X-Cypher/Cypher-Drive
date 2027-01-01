package com.arjit.Cypher.Drive.Entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "folders", uniqueConstraints = @UniqueConstraint(
        name = "uk_folders_parent_name", columnNames = {"parent_id", "name"}))
@Getter
@NoArgsConstructor
public class FolderEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "parent_id", nullable = false)
    private long parentId;

    public FolderEntity(String name, long parentId) {
        this.name = name;
        this.parentId = parentId;
    }

    public void rename(String name) {
        this.name = name;
    }
}
