package cn.fandit.file;

public record ImageFile(
        String id,
        long ownerId,
        String storageKey,
        String mediaType
) {
}