
package cn.fandit.item;

import cn.fandit.file.ImageFile;
import cn.fandit.file.ImageMapper;
import cn.fandit.file.ImageStore;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;

@Service
public class ItemImageService {

    private final ImageMapper images;
    private final ImageStore store;

    public ItemImageService(
        ImageMapper images,
        ImageStore store
    ) {
        this.images = images;
        this.store = store;
    }

    /**
     * 读取已经绑定到物品的图片。
     * 不允许通过此接口读取临时图片。
     */
    public byte[] read(long itemId) {

        ImageFile image = images.boundToItem(itemId);

        if (image == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "该物品没有可用图片"
            );
        }

        try {
            return store.read(image.storageKey());
        } catch (IOException ex) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "图片文件不存在"
            );
        }
    }
}
