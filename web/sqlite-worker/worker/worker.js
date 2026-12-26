// Adapted from AndroidX's sample worker for Room's WebWorkerSQLiteDriver. Local changes: `close`
// tests ids with `!= null` (ids start at 0, which the sample treated as missing; the driver sends
// null for the id it isn't closing), the lookups and error replies share helpers, and a
// request waits for a database another tab is writing.
import sqlite3InitModule from '@sqlite.org/sqlite-wasm';

let sqlite3 = null;

// Maps to track of active database connections and prepared statements by their unique IDs.
const databases = new Map(); // stores databaseId -> SQLiteDbObject
const statements = new Map(); // stores statementId -> SQLiteStatementObject

// Counters to generate unique IDs for new database connections and statements.
let nextDatabaseId = 0;
let nextStatementId = 0;

// How long to leave between tries at a database another tab is writing.
const BUSY_RETRY_MS = 250;

function postError(id, message) {
    postMessage({'id': id, error: message});
}

// Runs action, replying to request id with the message of anything it throws. With retry, a database another tab is
// writing is waited for instead, however long the write.
function runOrPostError(id, action, retry = null) {
    try {
        action();
    } catch (error) {
        if (retry && error.resultCode === sqlite3.capi.SQLITE_BUSY) {
            setTimeout(retry, BUSY_RETRY_MS);
        } else {
            postError(id, error.message);
        }
    }
}

// retry when database is in no transaction, so a statement refused as busy did nothing and can run again; else null,
// as only the whole transaction could be tried again.
function outsideTransaction(database, retry) {
    return database && sqlite3.capi.sqlite3_get_autocommit(database) ? retry : null;
}

// The entry for key in map, or undefined after replying to request id that the key is invalid.
function lookupOrPostError(id, map, key, kind) {
    const value = map.get(key);
    if (!value) {
        postError(id, "Invalid " + kind + " ID: " + key);
    }
    return value;
}

function openRequest(id, requestData) {
    runOrPostError(id, () => {
        const newDatabase = new sqlite3.oo1.OpfsDb(requestData.fileName);
        const newDatabaseId = nextDatabaseId++;
        databases.set(newDatabaseId, newDatabase);
        postMessage({'id': id, data: {'databaseId': newDatabaseId}});
    }, () => openRequest(id, requestData));
}

function prepareRequest(id, requestData) {
    runOrPostError(id, () => {
        const newStatementId = nextStatementId++;
        const resultData = {
            'statementId': newStatementId,
            'parameterCount': 0,
            'columnNames': []
        };
        const database = lookupOrPostError(id, databases, requestData.databaseId, "database");
        if (!database) {
            return;
        }
        const statement = database.prepare(requestData.sql);
        statements.set(newStatementId, statement);
        resultData.parameterCount = sqlite3.capi.sqlite3_bind_parameter_count(statement);
        for (let i = 0; i < statement.columnCount; i++) {
            resultData.columnNames.push(sqlite3.capi.sqlite3_column_name(statement, i));
        }
        postMessage({'id': id, data: resultData});
    }, outsideTransaction(databases.get(requestData.databaseId), () => prepareRequest(id, requestData)));
}

function stepRequest(id, requestData) {
    const statement = lookupOrPostError(id, statements, requestData.statementId, "statement");
    if (!statement) {
        return;
    }
    runOrPostError(id, () => {
        const resultData = {
            'rows': [],
            'columnTypes': []
        };
        statement.reset()
        statement.clearBindings()
        for (let i = 0; i < requestData.bindings.length; i++) {
            statement.bind(i + 1, requestData.bindings[i]);
        }
        while (statement.step()) {
            if (!resultData.columnTypes.length) {
                for (let i = 0; i < statement.columnCount; i++) {
                    resultData.columnTypes.push(sqlite3.capi.sqlite3_column_type(statement, i));
                }
            }
            resultData.rows.push(statement.get([]));
        }
        postMessage({'id': id, data: resultData});
    }, outsideTransaction(statement.db, () => stepRequest(id, requestData)));
}

function closeRequest(id, requestData) {
    if (requestData.statementId != null) {
        const statement = lookupOrPostError(id, statements, requestData.statementId, "statement");
        if (!statement) {
            return;
        }
        runOrPostError(id, () => {
            statement.finalize();
            statements.delete(requestData.statementId);
        });
    }

    if (requestData.databaseId != null) {
        const database = lookupOrPostError(id, databases, requestData.databaseId, "database");
        if (!database) {
            return;
        }
        runOrPostError(id, () => {
            database.close();
            databases.delete(requestData.databaseId);
        });
    }
}

// A map that links command names (strings) to their respective handler functions.
const commandMap = {
    'open': openRequest,
    'prepare': prepareRequest,
    'step': stepRequest,
    'close': closeRequest,
};

function handleMessage(e) {
    const requestMsg = e.data;
    if (!Object.hasOwn(requestMsg, 'data') && requestMsg.data == null) {
        postMessage(
            {'id': requestMsg.id, 'error': "Invalid request, missing 'data'."}
        );
        return;
    }
    if (!Object.hasOwn(requestMsg.data, 'cmd') && requestMsg.data.cmd == null) {
        postMessage(
            {'id': requestMsg.id, 'error': "Invalid request, missing 'cmd'."}
        );
        return;
    }
    const command = requestMsg.data.cmd;
    const requestHandler = commandMap[command];
    if (requestHandler) {
        requestHandler(requestMsg.id, requestMsg.data);
    } else {
        postMessage(
            {'id': requestMsg.id, 'error': "Invalid request, unknown command: '" + command + "'."}
        );
    }
}

const messageQueue = [];
onmessage = (e) => {
    if (!sqlite3) {
        messageQueue.push(e);
    } else {
        handleMessage(e);
    }
};

sqlite3InitModule().then(instance => {
    sqlite3 = instance;
    while (messageQueue.length > 0) {
        handleMessage(messageQueue.shift());
    }
});
