package cn.fandit.match;

import cn.fandit.item.Item;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.stereotype.Service;

@Service
public class RuleMatcher {
    public record Result(Item item, int score, List<String> reasons) {}

    // The caller filters by opposite kind, same category, different owner and OPEN status.
    public List<Result> rank(Item source, List<Item> candidates) {
        if (!source.status().equals("OPEN")) return List.of();
        return candidates.stream().map(other -> {
            long days = ChronoUnit.DAYS.between(source.eventDate(), other.eventDate());
            if (source.kind().equals("FOUND")) days = -days;
            if (days < 0 || days > 7) return null;
            List<String> reasons = new ArrayList<>(List.of("同类 +35"));
            int score = 35;
            if (source.color().trim().equalsIgnoreCase(other.color().trim())) {
                score += 25;
                reasons.add("同色 +25");
            }
            if (source.locationId() == other.locationId()) {
                score += 25;
                reasons.add("同地点 +25");
            }
            score += 15 - 2 * (int) days;
            reasons.add("相隔 " + days + " 天 +" + (15 - 2 * days));
            return new Result(other, score, reasons);
        }).filter(Objects::nonNull)
          .sorted(Comparator.comparingInt(Result::score).reversed().thenComparingLong(r -> r.item().id()))
          .limit(5).toList();
    }
}
