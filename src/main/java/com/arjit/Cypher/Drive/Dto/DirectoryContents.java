package com.arjit.Cypher.Drive.Dto;

import com.arjit.Cypher.Drive.Entity.FileEntity;

import java.util.List;

public record DirectoryContents(List<FolderEntry> folders, List<FileEntity> files) {}
