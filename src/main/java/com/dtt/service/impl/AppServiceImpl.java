package com.dtt.service.impl;

import com.dtt.exceptions.ExceptionHandlerUtil;
import com.dtt.model.ApiEndpoint;
import com.dtt.model.AppconfigModel;
import com.dtt.repo.ApiEndpointRepository;
import com.dtt.repo.AppConfigRepo;
import com.dtt.requestDTO.ApiResponse;
import com.dtt.requestDTO.AppconfigReqDTO;
import com.dtt.responseDTO.AppconfigResDTO;
import com.dtt.service.iface.AppserviceInf;
import org.hibernate.exception.ConstraintViolationException;
import org.hibernate.exception.DataException;
import org.hibernate.exception.GenericJDBCException;
import org.hibernate.exception.JDBCConnectionException;
import org.hibernate.exception.LockAcquisitionException;
import org.hibernate.exception.SQLGrammarException;
import jakarta.persistence.PessimisticLockException;
import jakarta.persistence.QueryTimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.stream.IntStream;

@Service
public class AppServiceImpl implements AppserviceInf {

	@Autowired
	AppConfigRepo appconfigRepository;

	@Autowired
	ApiEndpointRepository apiEndpointRepository;

	@Autowired
	ExceptionHandlerUtil exceptionHandlerUtil;

	@Override
	public ApiResponse appUpdateUrl(AppconfigReqDTO appconfigDTO) {
		try {
			if (appconfigDTO.getOsVersion() == null && appconfigDTO.getAppVersion() == null) {
				return exceptionHandlerUtil.createErrorResponse("api.response.invalid.input");
			}

			AppconfigModel appConfigModel = appconfigRepository.getAppConfig(appconfigDTO.getOsVersion());
			if (appConfigModel == null) {
				return exceptionHandlerUtil.createErrorResponse("api.response.config.not.found");
			}

			// Check update conditions
			if (compareVersions(appconfigDTO.getAppVersion(), appConfigModel.getMinimumVersion()) < 0) {
				return exceptionHandlerUtil.createSuccessResponse(
						"api.response.update.required",
						new AppconfigResDTO(appConfigModel.getLatestVersion(), false, true, appConfigModel.getUpdateLink())
				);
			} else if (compareVersions(appconfigDTO.getAppVersion(), appConfigModel.getLatestVersion()) < 0) {
				return exceptionHandlerUtil.createSuccessResponse(
						"api.response.update.recommended",
						new AppconfigResDTO(appConfigModel.getLatestVersion(), true, false, appConfigModel.getUpdateLink())
				);
			} else {
				return exceptionHandlerUtil.createSuccessResponse(
						"api.response.no.update.required",
						new AppconfigResDTO(appConfigModel.getLatestVersion(), false, false, null)
				);
			}

		} catch (JDBCConnectionException | ConstraintViolationException | DataException | LockAcquisitionException
				| PessimisticLockException | QueryTimeoutException | SQLGrammarException | GenericJDBCException ex) {
			ex.printStackTrace();
			return exceptionHandlerUtil.handleException(ex);
		} catch (Exception e) {
			return exceptionHandlerUtil.handleException(e);
		}
	}

	// Method to compare version strings using Stream API
	public static int compareVersions(String version1, String version2) {
		String[] v1 = version1.split("\\.");
		String[] v2 = version2.split("\\.");

		int maxLength = Math.max(v1.length, v2.length);

		return IntStream.range(0, maxLength)
				.map(i -> Integer.compare(
						i < v1.length ? Integer.parseInt(v1[i]) : 0,
						i < v2.length ? Integer.parseInt(v2[i]) : 0
				))
				.filter(result -> result != 0)
				.findFirst()
				.orElse(0);
	}

	@Override
	public ApiResponse saveconfig(AppconfigModel dto) {
		try {
			if (dto == null) {
				return exceptionHandlerUtil.createErrorResponse("api.response.dto.null");
			}

			if (dto.getLatestVersion() == null || dto.getLatestVersion().isEmpty()) {
				return exceptionHandlerUtil.createErrorResponse("api.response.latest.version.empty");
			}
			if (dto.getMinimumVersion() == null || dto.getMinimumVersion().isEmpty()) {
				return exceptionHandlerUtil.createErrorResponse("api.response.min.version.empty");
			}
			if (dto.getOsVersion() == null || dto.getOsVersion().isEmpty()) {
				return exceptionHandlerUtil.createErrorResponse("api.response.os.version.empty");
			}

			AppconfigModel savedAppConfig = appconfigRepository.save(dto);
			if (savedAppConfig != null) {
				return exceptionHandlerUtil.createSuccessResponse("api.response.config.saved.successfully", null);
			}
			return exceptionHandlerUtil.createErrorResponse("api.response.save.failed");

		} catch (JDBCConnectionException | ConstraintViolationException | DataException | LockAcquisitionException
				| PessimisticLockException | QueryTimeoutException | SQLGrammarException | GenericJDBCException ex) {
			ex.printStackTrace();
			return exceptionHandlerUtil.handleException(ex);
		} catch (Exception e) {
			return exceptionHandlerUtil.handleException(e);
		}
	}

	@Override
	public ApiResponse getAllConfig() {
		try {
			List<AppconfigModel> models = appconfigRepository.findAll();
			if (!models.isEmpty()) {
				return exceptionHandlerUtil.createSuccessResponse("api.response.config.list.found", models);
			}
			return exceptionHandlerUtil.createErrorResponse("api.response.no.records.found");

		} catch (JDBCConnectionException | ConstraintViolationException | DataException | LockAcquisitionException
				| PessimisticLockException | QueryTimeoutException | SQLGrammarException | GenericJDBCException ex) {
			ex.printStackTrace();
			return exceptionHandlerUtil.handleException(ex);
		} catch (Exception e) {
			return exceptionHandlerUtil.handleException(e);
		}
	}

	@Override
	public Map<String, String> getAllEndpointsAsMap() {
		List<ApiEndpoint> endpoints = apiEndpointRepository.findAll();
		Map<String, String> resultMap = new HashMap<>();

		for (ApiEndpoint endpoint : endpoints) {
			resultMap.put(endpoint.getKeyName(), endpoint.getValue());
		}
		return resultMap;
	}
}
