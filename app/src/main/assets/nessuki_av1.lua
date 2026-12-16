-- ANZ -->
-- Configure dav1d before decoder creation. File-local options expire on playlist changes.
mp.add_hook("on_preloaded", 50, function()
    for _, track in ipairs(mp.get_property_native("track-list", {})) do
        if track.type == "video" and not track.albumart then
            if track.codec ~= "av1" or (track["demux-fps"] or 0) < 47 then return end
            local w, h = track["demux-w"] or 0, track["demux-h"] or 0
            if math.max(w, h) < 1800 or math.min(w, h) < 720 then return end

            local options = mp.get_property_native("vd-lavc-o", {})
            if options.max_frame_delay ~= nil then return end
            -- Allow independent frames to be decoded concurrently on heterogeneous CPUs.
            options.max_frame_delay = "8"
            local ok = mp.set_property_native("file-local-options/vd-lavc-o", options)
            if ok then mp.msg.verbose("Enabled parallel AV1 decoding for high frame rate video") end
            return
        end
    end
end)
-- ANZ <--
