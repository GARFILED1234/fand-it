
package cn.fandit.file;

import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ImageMapper {

    @Select("""
            SELECT id,
                   owner_id AS ownerId,
                   storage_key AS storageKey,
                   media_type AS mediaType
            FROM item_image
            WHERE id = #{id}
              AND owner_id = #{ownerId}
              AND item_id IS NULL
              AND expires_at > CURRENT_TIMESTAMP
            """)
    ImageFile temporary(
        @Param("id") String id,
        @Param("ownerId") long ownerId
    );

    /**
     * 查询已绑定到指定物品的图片。
     */
    @Select("""
            SELECT image.id,
                   image.owner_id AS ownerId,
                   image.storage_key AS storageKey,
                   image.media_type AS mediaType
            FROM item_image image
            INNER JOIN item
                ON item.id = image.item_id
            WHERE item.id = #{itemId}
            LIMIT 1
            """)
    ImageFile boundToItem(
        @Param("itemId") long itemId
    );

    @Insert("""
            INSERT INTO item_image (
                id,
                owner_id,
                item_id,
                storage_key,
                media_type,
                expires_at
            )
            VALUES (
                #{id},
                #{ownerId},
                NULL,
                #{storageKey},
                #{mediaType},
                #{expiresAt}
            )
            """)
    int insert(
        @Param("id") String id,
        @Param("ownerId") long ownerId,
        @Param("storageKey") String storageKey,
        @Param("mediaType") String mediaType,
        @Param("expiresAt") LocalDateTime expiresAt
    );

    @Update("""
            UPDATE item_image
            SET item_id = #{itemId},
                expires_at = NULL
            WHERE id = #{id}
              AND owner_id = #{ownerId}
              AND item_id IS NULL
              AND expires_at > CURRENT_TIMESTAMP
            """)
    int bind(
        @Param("id") String id,
        @Param("ownerId") long ownerId,
        @Param("itemId") long itemId
    );

    @Delete("""
            DELETE FROM item_image
            WHERE id = #{id}
              AND owner_id = #{ownerId}
              AND item_id IS NULL
            """)
    int deleteTemporary(
        @Param("id") String id,
        @Param("ownerId") long ownerId
    );

    @Select("""
            SELECT storage_key
            FROM item_image
            WHERE item_id IS NULL
              AND expires_at <= CURRENT_TIMESTAMP
            """)
    List<String> expiredStorageKeys();

    @Delete("""
            DELETE FROM item_image
            WHERE item_id IS NULL
              AND expires_at <= CURRENT_TIMESTAMP
            """)
    int deleteExpired();
}
