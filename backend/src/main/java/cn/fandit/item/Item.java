package cn.fandit.item;

import java.time.LocalDate;

public record Item(
        long id,
        long ownerId,
        String kind,
        String title,
        int categoryId,
        int locationId,
        String color,
        String description,
        LocalDate eventDate,
        String status,
        String imageId
) {

    /**
     * 兼容原有十参数构造方式。
     */
    public Item(
            long id,
            long ownerId,
            String kind,
            String title,
            int categoryId,
            int locationId,
            String color,
            String description,
            LocalDate eventDate,
            String status
    ) {
        this(
                id,
                ownerId,
                kind,
                title,
                categoryId,
                locationId,
                color,
                description,
                eventDate,
                status,
                null
        );
    }
}