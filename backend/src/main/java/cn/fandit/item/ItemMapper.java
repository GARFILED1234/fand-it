package cn.fandit.item;

import org.apache.ibatis.annotations.*;
import java.util.List;

@Mapper
public interface ItemMapper {
    String FIELDS = "SELECT id,owner_id,kind,title,category_id,location_id,color,description,event_date,status, "
            + "EXISTS(SELECT 1 FROM item_image im WHERE im.item_id=item.id) AS has_image FROM item ";
    @Select(FIELDS + "WHERE id=#{id}")
    Item one(long id);

    @Select(FIELDS + "WHERE (#{kind}='' OR kind=#{kind}) AND (#{category}=0 OR category_id=#{category}) "
            + "AND (LOCATE(#{q},title)>0 OR LOCATE(#{q},description)>0) ORDER BY id DESC LIMIT 100")
    List<Item> list(String kind, int category, String q);

    @Select(FIELDS + "WHERE status='OPEN' AND kind!=#{kind} AND category_id=#{categoryId} AND owner_id!=#{ownerId}")
    List<Item> candidates(Item source);

    @Insert("""
            INSERT INTO item(owner_id,kind,title,category_id,location_id,color,description,event_date)
            VALUES(#{owner},#{d.kind},#{d.title},#{d.categoryId},#{d.locationId},#{d.color},#{d.description},#{d.eventDate})
            """)
    void insert(long owner, ItemDraft d);

    @Select("SELECT LAST_INSERT_ID()")
    long insertedId();

    @Update("UPDATE item SET status=#{next} WHERE id=#{id} AND status=#{expected}")
    int transition(long id, String expected, String next);
}
