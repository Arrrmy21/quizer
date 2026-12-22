package com.quizer.bot.topics;

import com.quizer.bot.backend.BackendDtos.TopicNode;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Lookup helpers over the backend topic tree. */
final class TopicTree {

  private final List<TopicNode> roots;
  private final Map<Long, TopicNode> byId = new HashMap<>();
  private final Map<Long, Long> parentOf = new HashMap<>();

  TopicTree(List<TopicNode> roots) {
    this.roots = roots;
    index(roots, null);
  }

  private void index(List<TopicNode> nodes, Long parentId) {
    for (TopicNode node : nodes) {
      byId.put(node.id(), node);
      if (parentId != null) {
        parentOf.put(node.id(), parentId);
      }
      index(node.children(), node.id());
    }
  }

  Set<Long> rootIds() {
    Set<Long> ids = new LinkedHashSet<>();
    roots.forEach(root -> ids.add(root.id()));
    return ids;
  }

  boolean isEmpty() {
    return roots.isEmpty();
  }

  /** Children of a node, or the roots for {@code null}. */
  List<TopicNode> childrenOf(Long id) {
    if (id == null) {
      return roots;
    }
    return find(id).map(TopicNode::children).orElse(roots);
  }

  Optional<TopicNode> find(long id) {
    return Optional.ofNullable(byId.get(id));
  }

  Long parentOf(long id) {
    return parentOf.get(id);
  }

  String path(Long id) {
    if (id == null || !byId.containsKey(id)) {
      return "";
    }
    Long parent = parentOf.get(id);
    String name = byId.get(id).name();
    return parent == null ? name : path(parent) + " / " + name;
  }

  boolean hasSelectedAncestor(long id, Set<Long> selected) {
    Long current = parentOf.get(id);
    while (current != null) {
      if (selected.contains(current)) {
        return true;
      }
      current = parentOf.get(current);
    }
    return false;
  }

  /** Drops unknown IDs and IDs already covered by a selected ancestor. */
  Set<Long> normalize(Collection<Long> selected) {
    Set<Long> known = new LinkedHashSet<>();
    for (Long id : selected) {
      if (byId.containsKey(id)) {
        known.add(id);
      }
    }
    Set<Long> result = new LinkedHashSet<>();
    for (Long id : known) {
      if (!hasSelectedAncestor(id, known)) {
        result.add(id);
      }
    }
    return result;
  }
}
