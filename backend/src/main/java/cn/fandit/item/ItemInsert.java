package cn.fandit.item;

/**
 * 物品插入命令。
 * 用于接收数据库自动生成的主键。
 */
public class ItemInsert {

    private long owner;
    private ItemDraft d;
    private Long id;

    public ItemInsert(long owner, ItemDraft draft) {
        this.owner = owner;
        this.d = draft;
    }

    public long getOwner() {
        return owner;
    }

    public void setOwner(long owner) {
        this.owner = owner;
    }

    public ItemDraft getD() {
        return d;
    }

    public void setD(ItemDraft d) {
        this.d = d;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }
}