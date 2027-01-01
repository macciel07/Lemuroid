/*
 *     Copyright (C) 2021  Filippo Scognamiglio
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#include "vfs.h"

#include <unistd.h>
#include <cerrno>
#include <cstdlib>
#include <cstring>
#include <cstddef>
#include <filesystem>
#include <optional>
#include <sys/stat.h>

#include "vfs/vfs_implementation.h"
#include "../log.h"
#include "../utils/utils.h"

namespace libretrodroid {

namespace {

// The files of the games are only ever read, often in small pieces all over the place. Going through buffered files
// costs several trips to the system for each piece, so these are read straight from their position. The regular
// implementation never sees them.
constexpr auto DIRECT_FILE = static_cast<enum vfs_scheme>(0x49);

bool isDirect(const struct retro_vfs_file_handle* stream) {
    return stream != nullptr && stream->scheme == DIRECT_FILE;
}

int64_t readDirect(struct retro_vfs_file_handle* stream, void* data, uint64_t length) {
    auto destination = static_cast<char*>(data);
    uint64_t done = 0;
    while (done < length) {
        ssize_t count = pread64(stream->fd, destination + done, length - done, (off64_t) stream->mappos);
        if (count < 0) {
            if (errno == EINTR) continue;
            return done > 0 ? (int64_t) done : -1;
        }
        if (count == 0) break;
        done += count;
        stream->mappos += count;
    }
    return (int64_t) done;
}

int64_t seekDirect(struct retro_vfs_file_handle* stream, int64_t offset, int position) {
    int64_t start = 0;
    if (position == RETRO_VFS_SEEK_POSITION_CURRENT) start = (int64_t) stream->mappos;
    if (position == RETRO_VFS_SEEK_POSITION_END) start = (int64_t) stream->size;
    if (start + offset < 0) return -1;
    stream->mappos = start + offset;
    return 0;
}

int closeDirect(struct retro_vfs_file_handle* stream) {
    int result = ::close(stream->fd);
    free(stream->orig_path);
    delete stream;
    return result;
}

} // namespace

const char *VFS::path(struct retro_vfs_file_handle* stream) {
    LOGV("VFS Calling path");
    if (isDirect(stream)) return stream->orig_path;
    return retro_vfs_file_get_path_impl(stream);
}

struct retro_vfs_file_handle* VFS::open(const char* path, unsigned int mode, unsigned int hints) {
    LOGV("VFS Calling open: %s %i", path, mode);
    auto result = VFS::getInstance().virtualOpen(path, mode, hints);
    if (result != nullptr) {
        return result;
    }

    return retro_vfs_file_open_impl(path, mode, hints);
}

int VFS::close(struct retro_vfs_file_handle *stream) {
    LOGV("VFS Calling close");
    if (isDirect(stream)) return closeDirect(stream);
    return retro_vfs_file_close_impl(stream);
}

int64_t VFS::size(struct retro_vfs_file_handle *stream) {
    LOGV("VFS Calling size");
    if (isDirect(stream)) return stream->size;
    return retro_vfs_file_size_impl(stream);
}

int64_t VFS::tell(struct retro_vfs_file_handle *stream) {
    LOGV("VFS Calling tell");
    if (isDirect(stream)) return (int64_t) stream->mappos;
    return retro_vfs_file_tell_impl(stream);
}

int64_t VFS::seek(struct retro_vfs_file_handle *stream, int64_t offset, int seek_position) {
    LOGV("VFS Calling seek");
    if (isDirect(stream)) return seekDirect(stream, offset, seek_position);
    return retro_vfs_file_seek_impl(stream, offset, seek_position);
}

int64_t VFS::read(struct retro_vfs_file_handle *stream, void *s, uint64_t len) {
    LOGV("VFS Calling read");
    if (isDirect(stream)) return readDirect(stream, s, len);
    return retro_vfs_file_read_impl(stream, s, len);
}

int64_t VFS::write(struct retro_vfs_file_handle *stream, const void *s, uint64_t len) {
    LOGV("VFS Calling write");
    if (isDirect(stream)) return -1;
    return retro_vfs_file_write_impl(stream, s, len);
}

int VFS::flush(struct retro_vfs_file_handle *stream) {
    LOGV("VFS Calling flush");
    if (isDirect(stream)) return 0;
    return retro_vfs_file_flush_impl(stream);
}

int VFS::remove(const char *path) {
    LOGV("VFS Calling remove");
    return retro_vfs_file_remove_impl(path);
}

int VFS::rename(const char *old_path, const char *new_path) {
    LOGV("VFS Calling rename");
    return retro_vfs_file_rename_impl(old_path, new_path);
}

int64_t VFS::truncate(struct retro_vfs_file_handle* stream, int64_t length) {
    LOGV("VFS Calling truncate");
    if (isDirect(stream)) return -1;
    return retro_vfs_file_truncate_impl(stream, length);
}

int VFS::stat(const char *path, int32_t *size) {
    LOGV("VFS Calling stat: %s", path);

    int64_t virtualSize = 0;
    int virtualResult = VFS::getInstance().virtualStat(path, &virtualSize);
    if (virtualResult != 0) {
        if (size != nullptr) {
            *size = static_cast<int32_t>(virtualSize);
        }
        return virtualResult;
    }

    return retro_vfs_stat_impl(path, size);
}

int VFS::mkdir(const char *dir) {
    LOGV("VFS Calling mkdir: %s", dir);
    return retro_vfs_mkdir_impl(dir);
}

struct retro_vfs_dir_handle* VFS::opendir(const char *dir, bool include_hidden) {
    LOGV("VFS Calling opendir: %s", dir);
    return retro_vfs_opendir_impl(dir, include_hidden);
}

bool VFS::readdir(struct retro_vfs_dir_handle *dirstream) {
    LOGV("VFS Calling readdir");
    return retro_vfs_readdir_impl(dirstream);
}

const char* VFS::direntGetName(struct retro_vfs_dir_handle *dirstream) {
    LOGV("VFS Calling dirent_get_name");
    return retro_vfs_dirent_get_name_impl(dirstream);
}

bool VFS::direntIsDir(struct retro_vfs_dir_handle *dirstream) {
    LOGV("VFS Calling dirent_is_dir");
    return retro_vfs_dirent_is_dir_impl(dirstream);
}

int VFS::closedir(struct retro_vfs_dir_handle *dirstream) {
    LOGV("VFS Calling closedir");
    return retro_vfs_closedir_impl(dirstream);
}

int VFS::stat64(const char *path, int64_t *size) {
    LOGV("VFS Calling stat_64: %s", path);

    int virtualResult = VFS::getInstance().virtualStat(path, size);
    if (virtualResult != 0) {
        return virtualResult;
    }

    if (path == nullptr || *path == '\0') {
        return 0;
    }

    struct stat statBuffer {};
    if (::stat(path, &statBuffer) < 0) {
        return 0;
    }

    if (size != nullptr) {
        *size = static_cast<int64_t>(statBuffer.st_size);
    }

    int result = RETRO_VFS_STAT_IS_VALID;
    if (S_ISDIR(statBuffer.st_mode)) {
        result |= RETRO_VFS_STAT_IS_DIRECTORY;
    }
    if (S_ISCHR(statBuffer.st_mode)) {
        result |= RETRO_VFS_STAT_IS_CHARACTER_SPECIAL;
    }
    return result;
}

retro_vfs_interface * VFS::getInterface() {
    using retro_vfs_stat_64_t = int (RETRO_CALLCONV *)(const char*, int64_t*);
    struct retro_vfs_interface_v4 {
        retro_vfs_interface v3;
        retro_vfs_stat_64_t stat_64;
    };
    static_assert(offsetof(retro_vfs_interface_v4, stat_64) == sizeof(retro_vfs_interface));

    static retro_vfs_interface_v4 interface {
      {
        /* Introduced in VFS API v1 */
        &VFS::path,
        &VFS::open,
        &VFS::close,
        &VFS::size,
        &VFS::tell,
        &VFS::seek,
        &VFS::read,
        &VFS::write,
        &VFS::flush,
        &VFS::remove,
        &VFS::rename,

        /* Introduced in VFS API v2 */
        &VFS::truncate,

        /* Introduced in VFS API v3 */
        &VFS::stat,
        &VFS::mkdir,
        &VFS::opendir,
        &VFS::readdir,
        &VFS::direntGetName,
        &VFS::direntIsDir,
        &VFS::closedir
      },

        /* Introduced in VFS API v4 */
        &VFS::stat64
    };

    return &interface.v3;
}

void VFS::initialize(std::vector<VFSFile> files) {
    this->virtualFiles = std::move(files);
}

void VFS::deinitialize() {
    virtualFiles.clear();
}

struct retro_vfs_file_handle* VFS::virtualOpen(const char *path, unsigned int mode, unsigned int hints) {
    LOGV("VFS Calling open: %s %i", path, mode);

    VFSFile* virtualFile = findVirtualFile(path);

    if (virtualFile == nullptr) {
        return nullptr;
    }

    LOGD("VFS Performing virtual file open: %s", virtualFile->getFileName().data());

    int file = dup(virtualFile->getFD());
    struct stat statBuffer {};
    if (file < 0 || fstat(file, &statBuffer) < 0) {
        if (file >= 0) ::close(file);
        return nullptr;
    }

    auto stream = new retro_vfs_file_handle {};
    stream->fd = file;
    stream->hints = hints;
    stream->size = statBuffer.st_size;
    stream->orig_path = strdup(virtualFile->getFileName().data());
    stream->scheme = DIRECT_FILE;

    return stream;
}

int VFS::virtualStat(const char *path, int64_t *size) {
    if (path == nullptr || *path == '\0') {
        return 0;
    }

    VFSFile *virtualFile = findVirtualFile(path);
    if (virtualFile == nullptr) {
        return 0;
    }

    struct stat statBuffer {};
    if (fstat(virtualFile->getFD(), &statBuffer) < 0) {
        return 0;
    }

    if (size != nullptr) {
        *size = static_cast<int64_t>(statBuffer.st_size);
    }
    return RETRO_VFS_STAT_IS_VALID;
}

VFSFile* VFS::findVirtualFile(const char *path) {
    if (path == nullptr) return nullptr;
    const std::filesystem::path requestedPath(path);
    for (auto& virtualFile : virtualFiles) {
        if (requestedPath == std::filesystem::path(virtualFile.getFileName())) {
            return &virtualFile;
        }
    }
    return nullptr;
}

} // namespace libretrodroid
