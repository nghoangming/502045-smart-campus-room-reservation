package com.smartcampus.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.smartcampus.entity.Room;
import org.junit.jupiter.api.Test;

class RoomCategoryTest {
    @Test
    void classroomAcceptsTheoryAndLabButNotStudyRooms() {
        Room room = mock(Room.class);
        when(room.getType()).thenReturn("THEORY");
        assertTrue(RoomCategory.matches(room, "CLASSROOM"));
        when(room.getType()).thenReturn("LAB");
        assertTrue(RoomCategory.matches(room, "CLASSROOM"));
        when(room.getType()).thenReturn("SELF_STUDY");
        assertFalse(RoomCategory.matches(room, "CLASSROOM"));
    }

    @Test
    void studyRequiresSelfStudyTypeAndKnownCategory() {
        Room room = mock(Room.class);
        when(room.getType()).thenReturn("SELF_STUDY");
        assertTrue(RoomCategory.matches(room, "STUDY"));
        assertFalse(RoomCategory.matches(room, "OTHER"));
    }

    @Test
    void missingRoomOrTypeNeverMatches() {
        assertFalse(RoomCategory.matches(null, "CLASSROOM"));
        Room room = mock(Room.class);
        assertFalse(RoomCategory.matches(room, "STUDY"));
    }
}
