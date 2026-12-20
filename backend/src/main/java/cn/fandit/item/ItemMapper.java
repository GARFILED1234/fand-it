package cn.fandit.item;

import org.apache.ibatis.annotations.*;
import java.time.LocalDate;
import java.util.List;

/**
 * 物品读写（D1）。
 *
 * 相对 v0.1 的改动：
 * 1. 删除固定 LIMIT 100 的 list，改为 page + count，支持 FR13 分页；
 * 2. 新增 updateOwn：仅发布者、仅 OPEN 状态可改，条件更新防并发覆盖；
 * 3. 新增 activeClaims：供认领服务校验「同一物品只有一条活动申请」。
 */
@Mapper
public interface ItemMapper {
    String FIELDS = "SELECT id,owner_id,kind,title,category_id,location_id,color,description,event_date,status, "
            + "EXISTS(SELECT 1 FROM item_image im WHERE im.item_id=item.id) AS has_image FROM item ";

    String FILTER = "WHERE status!='HIDDEN' AND (#{kind}='' OR kind=#{kind}) "
            + "AND (#{category}=0 OR category_id=#{category}) "
            + "AND (LOCATE(#{q},title)>0 OR LOCATE(#{q},description)>0) ";

    @Select(FIELDS + "WHERE id=#{id} AND status!='HIDDEN'")
    Item one(@Param("id") long id);

    @Select(FIELDS + "WHERE id=#{id} AND status!='HIDDEN' FOR UPDATE")
    Item lockVisible(@Param("id") long id);

    @Select(FIELDS + FILTER + "ORDER BY id DESC LIMIT #{size} OFFSET #{offset}")
    List<Item> page(@Param("kind") String kind, @Param("category") int category, @Param("q") String q,
                    @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT COUNT(*) FROM item " + FILTER)
    int count(@Param("kind") String kind, @Param("category") int category, @Param("q") String q);

    @Select(FIELDS + "WHERE status='OPEN' AND kind!=#{kind} AND category_id=#{categoryId} AND owner_id!=#{ownerId}")
    List<Item> candidates(Item source);

    @Insert("""
            INSERT INTO item(owner_id,kind,title,category_id,location_id,color,description,event_date)
            VALUES(#{owner},#{d.kind},#{d.title},#{d.categoryId},#{d.locationId},#{d.color},#{d.description},#{d.eventDate})
            """)
    void insert(@Param("owner") long owner, @Param("d") ItemDraft d);

    @Select("SELECT LAST_INSERT_ID()")
    long insertedId();

    @Update("UPDATE item SET status=#{next} WHERE id=#{id} AND status=#{expected}")
    int transition(@Param("id") long id, @Param("expected") String expected, @Param("next") String next);

    @Update("UPDATE item SET title=#{title}, category_id=#{categoryId}, location_id=#{locationId}, "
            + "color=#{color}, description=#{description}, event_date=#{eventDate} "
            + "WHERE id=#{id} AND owner_id=#{ownerId} AND status='OPEN'")
    int updateOwn(@Param("id") long id, @Param("ownerId") long ownerId, @Param("title") String title,
                  @Param("categoryId") int categoryId, @Param("locationId") int locationId,
                  @Param("color") String color, @Param("description") String description,
                  @Param("eventDate") LocalDate eventDate);

    @Select("SELECT COUNT(*) FROM claim WHERE item_id=#{itemId} AND status IN ('PENDING','APPROVED')")
    int activeClaims(@Param("itemId") long itemId);
}