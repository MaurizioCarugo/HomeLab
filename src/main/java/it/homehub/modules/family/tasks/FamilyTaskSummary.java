package it.homehub.modules.family.tasks;

import java.util.List;

public record FamilyTaskSummary(long openCount, List<FamilyTaskView> dueTasks) {
}
