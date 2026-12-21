package cn.fandit.match;

import cn.fandit.item.Item;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MatchRecordService {

    private final MatchRecordMapper records;

    public MatchRecordService(MatchRecordMapper records) {
        this.records = records;
    }

    /**
     * 保存匹配结果。
     * 根据失物和招领物品的类型确定 lost_id、found_id。
     * 数据库联合主键负责去重，重复匹配时更新分数和理由。
     */
    @Transactional
    public void save(Item source, List<RuleMatcher.Result> results) {
        if (source == null || results == null || results.isEmpty()) {
            return;
        }

        for (RuleMatcher.Result result : results) {
            Item other = result.item();

            long lostId;
            long foundId;

            if ("LOST".equals(source.kind())) {
                lostId = source.id();
                foundId = other.id();
            } else {
                lostId = other.id();
                foundId = source.id();
            }

            String reasons = String.join("；", result.reasons());

            records.saveOrUpdate(
                lostId,
                foundId,
                result.score(),
                reasons
            );
        }
    }
}
