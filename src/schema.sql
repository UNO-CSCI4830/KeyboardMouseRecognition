-- When making changes, make sure to check if the cache will need updating too. Also delete automation.db. 
CREATE TABLE IF NOT EXISTS Sequence (
    SequenceID INTEGER PRIMARY KEY AUTOINCREMENT
);

CREATE TABLE IF NOT EXISTS Action (
    ActionID INTEGER PRIMARY KEY AUTOINCREMENT,
    SequenceID INTEGER NOT NULL,
    ActionOrder INTEGER NOT NULL,
    ActionType TEXT NOT NULL,
    ActionValue TEXT NOT NULL,
    KeyCode INTEGER,
    DelayMs INTEGER NOT NULL DEFAULT 0,
    WindowInfo TEXT NOT NULL DEFAULT '',
    FOREIGN KEY (SequenceID) REFERENCES Sequence(SequenceID)
    ON DELETE CASCADE,
    UNIQUE (SequenceID, ActionOrder)
);

CREATE TABLE IF NOT EXISTS SequenceStats (
    SequenceID INTEGER PRIMARY KEY,
    DetectionCount INTEGER NOT NULL DEFAULT 0,
    ApprovalCount INTEGER NOT NULL DEFAULT 0,
    DismissalCount INTEGER NOT NULL DEFAULT 0,
    ReplaySpeed REAL NOT NULL DEFAULT 1.5 CHECK (ReplaySpeed > 0),
    OccurrenceCount INTEGER NOT NULL DEFAULT 1,
    FOREIGN KEY (SequenceID) REFERENCES Sequence(SequenceID)
    ON DELETE CASCADE
);
