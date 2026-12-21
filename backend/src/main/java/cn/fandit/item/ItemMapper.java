
package cn.fandit.item;

import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface ItemMapper {

    String FIELDS = """
            SELECT i.id,i.owner_id,i.kind,i.title,i.category_id,
                   i.location_id,i.color,i.description,i.event_date,i.status,
                   EXISTS(
                       SELECT 1 FROM item_image img
                       WHERE img.item_id=i.id
                   ) AS has_image
            FROM item i
            """;

    @Select(FIELDS + "WHERE i.id=#{id}")
    Item one(long id);

    @Select(FIELDS + """
            WHERE (#{kind}='' OR i.kind=#{kind})
              AND (#{category}=0 OR i.category_id=#{category})
              AND (
                  LOCATE(#{q},i.title)>0
                  OR LOCATE(#{q},i.description)>0
              )
            ORDER BY i.id DESC
            LIMIT 100
            """)
    List<Item> list(String kind, int category, String q);

    @Select(FIELDS + """
            WHERE i.status='OPEN'
              AND i.kind!=#{kind}
              AND i.category_id=#{categoryId}
              AND i.owner_id!=#{ownerId}
            """)
    List<Item> candidates(Item source);

    @Insert("""
            INSERT INTO item(
                owner_id,kind,title,category_id,location_id,
                color,description,event_date
            )
            VALUES(
                #{owner},#{d.kind},#{d.title},#{d.categoryId},
                #{d.locationId},#{d.color},#{d.description},#{d.eventDate}
            )
            """)
    void insert(long owner, ItemDraft d);

    @Select("SELECT LAST_INSERT_ID()")
    long insertedId();

    @Update("""
            UPDATE item
            SET status=#{next}
            WHERE id=#{id} AND status=#{expected}
            """)
    int transition(long id, String expected, String next);
}
