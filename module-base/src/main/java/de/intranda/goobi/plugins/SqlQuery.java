package de.intranda.goobi.plugins;

import java.util.List;

public record SqlQuery(String sql, List<Object> params) {

    public Object[] paramArray() {
        return params.toArray();
    }
}
