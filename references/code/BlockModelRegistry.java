package com.voxel.block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.voxel.ResourceUtils;

public class BlockModelRegistry {
    private static final Map<Integer, BlockModel> models = new HashMap<>();

    public static void load() {
        String manifestJson = ResourceUtils.loadAsString("/models/blocks.json");
        Map<String, Object> manifest = new JsonParser(manifestJson).parseObject();

        for (var entry : manifest.entrySet()) {
            int blockId = Integer.parseInt(entry.getKey());
            String modelFile = "/models/" + entry.getValue() + ".json";
            String modelJson = ResourceUtils.loadAsString(modelFile);
            models.put(blockId, parseModel(modelJson));
        }
    }

    private static BlockModel parseModel(String json) {
        Map<String, Object> root = new JsonParser(json).parseObject();

        Map<String, Integer> textures = new HashMap<>();
        @SuppressWarnings("unchecked")
        Map<String, Object> texMap = (Map<String, Object>) root.get("textures");
        for (var e : texMap.entrySet())
            textures.put(e.getKey(), ((Number) e.getValue()).intValue());

        List<BlockModel.ModelElement> elements = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Object> elemsList = (List<Object>) root.get("elements");
        for (Object elemObj : elemsList) {
            @SuppressWarnings("unchecked")
            Map<String, Object> elem = (Map<String, Object>) elemObj;
            elements.add(parseElement(elem));
        }

        BlockModel model = new BlockModel();
        model.textures = textures;
        model.elements = elements;
        return model;
    }

    private static BlockModel.ModelElement parseElement(Map<String, Object> elem) {
        BlockModel.ModelElement me = new BlockModel.ModelElement();
        @SuppressWarnings("unchecked")
        List<Object> fromList = (List<Object>) elem.get("from");
        me.from = new int[]{
            ((Number) fromList.get(0)).intValue(),
            ((Number) fromList.get(1)).intValue(),
            ((Number) fromList.get(2)).intValue()
        };
        @SuppressWarnings("unchecked")
        List<Object> toList = (List<Object>) elem.get("to");
        me.toPos = new int[]{
            ((Number) toList.get(0)).intValue(),
            ((Number) toList.get(1)).intValue(),
            ((Number) toList.get(2)).intValue()
        };

        me.faces = new HashMap<>();
        @SuppressWarnings("unchecked")
        Map<String, Object> facesMap = (Map<String, Object>) elem.get("faces");
        for (var entry : facesMap.entrySet()) {
            @SuppressWarnings("unchecked")
            Map<String, Object> faceMap = (Map<String, Object>) entry.getValue();
            BlockModel.ModelFace face = new BlockModel.ModelFace();
            face.texture = (String) faceMap.get("texture");
            String cullStr = (String) faceMap.get("cull");
            face.cull = cullStr != null ? BlockModel.dirFromString(cullStr) : -1;
            me.faces.put(BlockModel.dirFromString(entry.getKey()), face);
        }
        return me;
    }

    public static BlockModel get(int blockId) {
        BlockModel m = models.get(blockId);
        return m;
    }
}
