package cn.fandit.match;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MatchRecordMapper {

    @Insert("""
        INSERT INTO match_record (
            lost_id,
            found_id,
            score,
            reasons
        )
        VALUES (
            #{lostId},
            #{foundId},
            #{score},
            #{reasons}
        )
        ON DUPLICATE KEY UPDATE
            score = VALUES(score),
            reasons = VALUES(reasons)
        """)
    int saveOrUpdate(
        @Param("lostId") long lostId,
        @Param("foundId") long foundId,
        @Param("score") int score,
        @Param("reasons") String reasons
    );
}
