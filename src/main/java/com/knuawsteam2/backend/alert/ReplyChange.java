package com.knuawsteam2.backend.alert;

/** 응답을 다시 보냈을 때 무엇이 바뀌었는지. */
public enum ReplyChange {
    /** SAFE 와 HELP 사이를 바꿨다. (처음 응답한 경우도 포함한다.) */
    STATUS_CHANGED,
    /** HELP 그대로 위치만 바뀌었다. */
    LOCATION_UPDATED,
    /** 바뀐 것이 없다. */
    UNCHANGED
}
