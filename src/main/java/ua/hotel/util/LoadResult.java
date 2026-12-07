package ua.hotel.util;

import java.util.List;

public record LoadResult(int read, int added, List<RejectedRecord> rejected) {
}