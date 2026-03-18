package com.disksight.service;

import com.disksight.model.DiffResult;
import com.disksight.model.DiffResult.DiffItem;
import com.disksight.model.DiffResult.DiffItem.ChangeType;
import com.disksight.model.DirEntry;
import com.disksight.model.Snapshot;

import java.util.*;

public class DiffAnalyzer {

    public DiffResult compare(Snapshot oldSnap, Snapshot newSnap) {
        DiffResult result = new DiffResult(
                oldSnap.getId(), newSnap.getId(),
                oldSnap.getTimestamp(), newSnap.getTimestamp());

        Map<String, DirEntry> oldMap = toMap(oldSnap.getEntries());
        Map<String, DirEntry> newMap = toMap(newSnap.getEntries());

        List<DiffItem> items = new ArrayList<>();

        // Find new and changed entries
        for (Map.Entry<String, DirEntry> entry : newMap.entrySet()) {
            String path = entry.getKey();
            DirEntry newEntry = entry.getValue();
            DirEntry oldEntry = oldMap.get(path);

            if (oldEntry == null) {
                items.add(new DiffItem(path, newEntry.getName(), ChangeType.ADDED,
                        0, newEntry.getSize(), newEntry.getModifiedTime()));
            } else {
                long delta = newEntry.getSize() - oldEntry.getSize();
                if (delta > 0) {
                    items.add(new DiffItem(path, newEntry.getName(), ChangeType.GREW,
                            oldEntry.getSize(), newEntry.getSize(), newEntry.getModifiedTime()));
                } else if (delta < 0) {
                    items.add(new DiffItem(path, newEntry.getName(), ChangeType.SHRUNK,
                            oldEntry.getSize(), newEntry.getSize(), newEntry.getModifiedTime()));
                }
            }
        }

        // Find removed entries
        for (Map.Entry<String, DirEntry> entry : oldMap.entrySet()) {
            if (!newMap.containsKey(entry.getKey())) {
                DirEntry old = entry.getValue();
                items.add(new DiffItem(entry.getKey(), old.getName(), ChangeType.REMOVED,
                        old.getSize(), 0, old.getModifiedTime()));
            }
        }

        // Sort by absolute delta descending
        items.sort((a, b) -> Long.compare(Math.abs(b.getSizeDelta()), Math.abs(a.getSizeDelta())));
        result.setItems(items);
        return result;
    }

    private Map<String, DirEntry> toMap(List<DirEntry> entries) {
        Map<String, DirEntry> map = new HashMap<>();
        if (entries != null) {
            for (DirEntry e : entries) {
                map.put(e.getPath(), e);
            }
        }
        return map;
    }
}
