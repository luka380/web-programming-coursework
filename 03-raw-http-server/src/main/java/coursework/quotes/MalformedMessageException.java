package coursework.quotes;

import java.io.IOException;

/** The other side sent something that this HTTP implementation cannot accept. */
class MalformedMessageException extends IOException {
    private final int status;

    MalformedMessageException(String message) {
        this(400, message);
    }

    MalformedMessageException(int status, String message) {
        super(message);
        this.status = status;
    }

    /** The status to answer with if the message was a request. */
    int status() {
        return status;
    }
}
