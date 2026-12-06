// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import io.github.solcott.activitytracker.lexicon.NoParams
import io.github.solcott.activitytracker.lexicon.NoParamsSerializer
import io.github.solcott.activitytracker.lexicon.XrpcQuery

/**
 * `com.example.gen.listThings`
 */
public object ListThings {
    public val method: XrpcQuery<NoParams, ThingRecord.Part> =
            XrpcQuery("com.example.gen.listThings", NoParamsSerializer, ThingRecord.Part.serializer())
}
