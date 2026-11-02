package com.swapify.service;

import com.swapify.model.User;
import com.swapify.repository.SearchRepository;
import com.swapify.util.AuthHelper;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Service containing search, browsing, filtering, and pagination business logic.
// Matches controllers/searchController.js in Node.js.
@Service
public class SearchService {

    private static final int DEFAULT_PAGE_SIZE = 12;

    private final SearchRepository searchRepository;
    private final AuthHelper authHelper;

    // Constructor injection
    public SearchService(SearchRepository searchRepository, AuthHelper authHelper) {
        this.searchRepository = searchRepository;
        this.authHelper = authHelper;
    }

    // Browses and filters skill swap partners across the platform.
    @SuppressWarnings("unchecked")
    public Map<String, Object> browsePartners(
            String q,
            String searchParam,
            Integer categoryId,
            String level,
            String meetingMode,
            String location,
            String sort,
            Integer pageParam,
            Integer limitParam,
            HttpServletRequest request) {

        // Optional authentication: current user ID is used to exclude self, apply block rules, and score best matches
        User currentUser = authHelper.getOptionalUser(request);
        int currentUserId = currentUser != null ? currentUser.getId() : 0;

        // Consolidate search text ('q' or 'search')
        String search = (q != null && !q.trim().isEmpty()) ? q : searchParam;

        if (meetingMode == null || meetingMode.trim().isEmpty()) {
            meetingMode = "all";
        }

        if (sort == null || sort.trim().isEmpty()) {
            sort = "newest";
        }

        int page = (pageParam != null && pageParam > 0) ? pageParam : 1;
        int limit = (limitParam != null && limitParam > 0) ? limitParam : DEFAULT_PAGE_SIZE;
        int offset = (page - 1) * limit;

        Map<String, Object> queryResult = searchRepository.browsePartners(
                currentUserId,
                search,
                categoryId,
                level,
                meetingMode,
                location,
                sort,
                limit,
                offset
        );

        int totalCount = (int) queryResult.get("totalCount");
        List<Map<String, Object>> users = (List<Map<String, Object>>) queryResult.get("users");
        int totalPages = (int) Math.ceil((double) totalCount / limit);
        if (totalPages < 1) {
            totalPages = 1;
        }

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("success", true);
        response.put("page", page);
        response.put("totalPages", totalPages);
        response.put("totalCount", totalCount);
        response.put("limit", limit);
        response.put("users", users);
        response.put("sortApplied", sort);
        return response;
    }
}
