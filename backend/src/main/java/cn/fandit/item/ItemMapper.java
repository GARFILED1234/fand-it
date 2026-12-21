package cn.fandit.item;

import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ItemMapper {

    String FIELDS = """
            SELECT
                item.id,
                item.owner_id,
                item.kind,
                item.title,
                item.category_id,
                item.location_id,
                item.color,
                item.description,
                item.event_date,
                item.status,
                (
                    SELECT image.id
                    FROM item_image image
                    WHERE image.item_id = item.id
                ) AS imageId
            FROM item
            """;

    @Select(FIELDS + " WHERE item.id = #{id}")
    Item one(@Param("id") long id);

    @Select(FIELDS + """
            WHERE (#{kind} = '' OR item.kind = #{kind})
              AND (#{category} = 0 OR item.category_id = #{category})
              AND (
                    LOCATE(#{q}, item.title) > 0
                    OR LOCATE(#{q}, item.description) > 0
              )
            ORDER BY item.id DESC
            LIMIT 100
            """)
    List<Item> list(
            @Param("kind") String kind,
            @Param("category") int category,
            @Param("q") String q
    );

    @Select(FIELDS + """
            WHERE item.status = 'OPEN'
              AND item.kind != #{source.kind}
              AND item.category_id = #{source.categoryId}
              AND item.owner_id != #{source.ownerId}
            """)
    List<Item> candidates(
            @Param("source") Item source
    );

    @Insert("""
            INSERT INTO item (
                owner_id,
                kind,
                title,
                category_id,
                location_id,
                color,
                description,
                event_date
            )
            VALUES (
                #{owner},
                #{d.kind},
                #{d.title},
                #{d.categoryId},
                #{d.locationId},
                #{d.color},
                #{d.description},
                #{d.eventDate}
            )
            """)
    @Options(
            useGeneratedKeys = true,
            keyProperty = "id"
    )
    int insert(ItemInsert command);

    @Update("""
            UPDATE item
            SET status = #{next}
            WHERE id = #{id}
              AND status = #{expected}
            """)
    int transition(
            @Param("id") long id,
            @Param("expected") String expected,
            @Param("next") String next
    );
}
