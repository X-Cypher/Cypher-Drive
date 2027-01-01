# Cypher Drive Backend

A Spring Boot REST API for storing and retrieving files. It writes file bytes to the local filesystem and stores metadata in MySQL. [Frontend repository and setup](https://github.com/X-Cypher/Cypher-Drive-Frontend)

## What it does

- Accepts multipart uploads to My Drive or a folder. Concurrent uploads with the same name in one location reserve distinct filenames, such as `notes.txt` and `notes (1).txt`. Different folders can use the same filename.
- Attempts to remove an incomplete file if writing the bytes or saving its metadata fails. The API returns an error status for failed uploads.
- Lists file metadata, downloads file contents as attachments, and permanently deletes files.
- Creates root folders and subfolders, and lists a location's immediate folders and files. Folder names must be unique within a parent. The same folder name can appear under different parents.
- Renames folders by ID and permanently deletes folder trees. A rename updates the display name and keeps the stored files in their existing directories.

## Run locally

Use **Java 21**, **Apache Maven** (the project pins 3.10.2 in its wrapper configuration), and **MySQL** (verified with 8.4). Run `mvn` directly because the wrapper launcher scripts are absent from this checkout.

Create a local MySQL database named `cypher_drive` and a dedicated user with access to that database. For a development setup, a MySQL administrator can run:

```sql
CREATE DATABASE cypher_drive;
CREATE USER 'cypher_drive'@'127.0.0.1' IDENTIFIED BY 'replace-with-a-local-password';
GRANT ALL PRIVILEGES ON cypher_drive.* TO 'cypher_drive'@'127.0.0.1';
```

From the backend repository root, set the connection details and start the app. Use the password you set in MySQL.

```bash
export SPRING_DATASOURCE_URL='jdbc:mysql://127.0.0.1:3306/cypher_drive'
export SPRING_DATASOURCE_USERNAME='cypher_drive'
read -rsp 'MySQL password: ' SPRING_DATASOURCE_PASSWORD
printf '\n'
export SPRING_DATASOURCE_PASSWORD
export SPRING_JPA_HIBERNATE_DDL_AUTO=update
export SERVER_ADDRESS=127.0.0.1
mvn spring-boot:run
```

The API listens on port `8080` by default and the browser origin allowlist includes `http://localhost:3000`. Hibernate creates or updates the `files` and `folders` tables with the development setting above. Existing root uploads stay under `uploads/`. Folder uploads go under `folder-uploads/<folderId>/`. Both storage paths are relative to the backend working directory. Keep the directories writable and use the same working directory when restarting.

## API

All endpoints are under `/api/files`.

| Method | Path | Behavior |
| --- | --- | --- |
| GET | `/browse` | Returns `{ "folders": [], "files": [] }` for My Drive. Supply `?parentId=42` to browse the immediate contents of folder 42. An unknown folder returns HTTP 404. |
| POST | `/folders` | Accepts JSON with `name` and optional `parentId`. Returns HTTP 201 with the new folder's `id` and `name`. An invalid name returns 400, an unknown parent returns 404, and a duplicate sibling name returns 409. |
| PATCH | `/folders/{folderId}` | Accepts JSON with `name` and returns HTTP 200 with the same ID and updated name. An invalid name returns 400, an unknown folder returns 404, and a duplicate sibling name returns 409. |
| DELETE | `/folders/{folderId}` | Permanently deletes the folder, nested folders, and their files. Returns HTTP 204, or 404 if the folder is missing. A recorded file outside its folder's storage directory returns 409 so the data can be reviewed before deletion. |
| GET | `/list` | Returns root-level metadata by default. Add `?parentId=42` to list files with that parent ID. |
| GET | `/all` | Returns all file metadata. |
| POST | `/upload` | Accepts one multipart field named `file`. Omit `parentId` for a root upload, or supply an existing folder ID. Returns HTTP 200 once the file and metadata are saved, or HTTP 404 if the supplied folder is missing. |
| GET | `/download/{fileId}` | Returns the stored file as an attachment. Returns HTTP 404 for a missing entry or unreadable file. |
| DELETE | `/delete/{fileId}` | Removes the metadata and stored file. Returns HTTP 404 when the ID is missing. |

Metadata responses include `id`, `name`, `path`, `type`, `size` in bytes, `parentId`, and `createdAt`. Clients should use the file ID with the download endpoint. The `path` field is an absolute path on the server.

Uploads can return **400** for an invalid filename or missing file field, **413** for a request over the configured multipart limit, and **500** for a storage or database failure. The default per-file limit is **1 MB**. Override the limits with `SPRING_SERVLET_MULTIPART_MAX_FILE_SIZE` and `SPRING_SERVLET_MULTIPART_MAX_REQUEST_SIZE` when needed. Set the request limit above the file limit to allow for multipart overhead.

Try an upload with disposable data:

```bash
sample_file=$(mktemp)
printf 'Cypher Drive smoke test\n' > "$sample_file"
curl --fail-with-body -F "file=@${sample_file};filename=sample.txt" \
  http://localhost:8080/api/files/upload
curl --fail-with-body http://localhost:8080/api/files/browse
rm -f "$sample_file"
```

Use the file ID from the browse response to download the sample, then delete it through the frontend or the delete endpoint.

To create a root folder, send `{"name":"Projects"}` as JSON to `POST /api/files/folders`. Use the returned folder `id` as a multipart field such as `-F 'parentId=42'` when uploading a file into it. To create a subfolder, supply that ID as `parentId` in the folder creation JSON. Omit it for root folders and root uploads.

## Use it safely

| Do | Avoid |
| --- | --- |
| Bind the API to loopback for local development. | Public exposure or real user data before adding authentication and per-file authorization. |
| Keep database credentials in environment variables. Use a dedicated development database for testing and schema updates. | Committing credentials, database exports, or uploaded files. |
| Back up the MySQL database, `uploads/`, and `folder-uploads/` together. | Moving stored files, editing their paths directly, or relying on a partial backup. |
| Check the API log when a write or cleanup fails. Folder deletion commits the database changes before removing the bytes from disk. After a crash or disk cleanup error, reconcile the upload directories with database records. | Treating folder deletion as reversible or assuming a successful database commit guarantees that every byte was removed from disk. |

## Develop and verify

The [`Dto` package](src/main/java/com/arjit/Cypher/Drive/Dto) contains the folder API records. `FolderRequest` and `FolderRenameRequest` carry the create and rename payloads. `FolderEntry` carries the folder ID and name, and `DirectoryContents` groups the folders and files returned by browsing.

In [`FileController.createFolder()`](src/main/java/com/arjit/Cypher/Drive/Controller/FileController.java), the controller reads the name and parent ID from the request, passes them to `FileService.createFolder()`, and maps the saved entity to a `FolderEntry` for the HTTP 201 response.

Run `mvn verify` from the backend repository root with the MySQL settings above pointed at a disposable development database. The suite checks Spring startup, concurrent same-name uploads, partial-write cleanup, and failed metadata saves.

## To do

- [ ] Add authentication and per-file authorization before exposing the service.
- [ ] Return a metadata response that excludes internal storage paths.
- [ ] Make storage location configurable and add orphan-file reconciliation.
- [ ] Add a folder move endpoint.
- [ ] Add recoverable deletion before enabling Trash in the frontend.

## Keep this README current

Update this README in the same change as any backend work. Keep the endpoints, configuration, storage behavior, and verification steps aligned with the code. For API changes that affect both repositories, update both READMEs.
