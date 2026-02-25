package com.dtt.service.impl;


import com.dtt.enums.IdentifierType;
import com.dtt.enums.ResponseType;
import com.dtt.exceptions.ExceptionHandlerUtil;
import com.dtt.model.Subscriber;
import com.dtt.model.SubscriberOnboardingData;
import com.dtt.repo.SubscriberOnboardingDataRepoIface;
import com.dtt.repo.SubscriberRepoIface;
import com.dtt.requestDTO.ApiResponse;
import com.dtt.responseDTO.*;
import com.dtt.service.iface.ProvisioningServiceIface;
import com.dtt.utils.AppUtil;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.Base64;
import java.util.Optional;

@Service
public class ProvisioningServiceImpl implements ProvisioningServiceIface {


    @Autowired
    SubscriberRepoIface subscriberRepoIface;

    @Autowired
    SubscriberOnboardingDataRepoIface subscriberOnboardingDataRepoIface;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    ExceptionHandlerUtil exceptionHandlerUtil;

    private static final Logger logger = LoggerFactory.getLogger(ProvisioningServiceImpl.class);


    @Override
    public ApiResponse getProfileDetailsForProvisioning(IdentifierType identifierType, ResponseType responseType,String identifierValue) {

        try {
            logger.info("Fetching profile | identifierType={} | identifierValue={} | responseType={}", identifierType, identifierValue,responseType);
            Optional<SubscriberOnboardingData> profileOpt = fetchProfile(identifierValue, identifierType);


            if (profileOpt.isEmpty()) {
                return exceptionHandlerUtil.createErrorResponse( "api.error.profile.not.found");
            }



            SubscriberOnboardingData profile = profileOpt.get();

            System.out.println("Subscriber Doc Reposne" + profile.getNiraResponse());

            logger.info("Subscriber Document Response:::"+ profile.getNiraResponse());



//           if(!verifyHmac(profile.getNiraResponse(),profile.getDocumentResponseHash())){
//               return AppUtil.createApiResponse(false,"Data is tempered",null);
//            }



            Object responseDto = buildResponse(profile, responseType, identifierValue);
            return exceptionHandlerUtil.createSuccessResponse( "api.response.fetched",responseDto);

        }catch (Exception e){
            e.printStackTrace();
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        }
    }




    private Optional<SubscriberOnboardingData> fetchProfile(
            String identifierValue,
            IdentifierType identifierType) {

        try {

            return switch (identifierType) {

                case passportNumber -> {
//                    Subscriber subscriber = subscriberRepoIface.findbyDocumentNumber(identifierValue);
                    Subscriber subscriber = subscriberRepoIface.findByPassportNumber(identifierValue);

                    if (subscriber == null || subscriber.getSubscriberUid() == null) {
                        logger.info("No subscriber found for passportNumber={}", identifierValue);
                        yield Optional.empty();
                    }

                    yield subscriberOnboardingDataRepoIface
                            .findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(
                                    subscriber.getSubscriberUid()
                            );
                }

                case IDNumber -> {
//                    Subscriber subscriber =
//                            subscriberRepoIface.findByNationalId(identifierValue);
                    Subscriber subscriber = subscriberRepoIface.findByNationalIdNumber(identifierValue);

                    if (subscriber == null || subscriber.getSubscriberUid() == null) {
                        logger.info("No subscriber found for Emirates ID={}", identifierValue);
                        yield Optional.empty();
                    }

                    yield subscriberOnboardingDataRepoIface
                            .findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(
                                    subscriber.getSubscriberUid()
                            );
                }

                case SUID -> subscriberOnboardingDataRepoIface
                        .findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(
                                identifierValue
                        );
            };
        } catch (Exception ex) {
            logger.info("Error fetching profile. identifierType={}, identifierValue={}",
                    identifierType, identifierValue, ex);
            return Optional.empty();
        }
    }







    private Object buildResponse(
            SubscriberOnboardingData profile,
            ResponseType responseType,
            String identifierValue) {

        try {
            JsonNode root = objectMapper.readTree(profile.getNiraResponse());

            JsonNode dataNode = root
                    .path("customerDetails")
                    .path("Result")
                    .path("Data");

            JsonNode personalInfo = dataNode.path("PersonalInfo");
            JsonNode passport = dataNode.path("ActivePassport");
            JsonNode residence = dataNode.path("ResidenceInfo");
            JsonNode documents = dataNode.path("Documents");
            JsonNode sponsor = dataNode.path("SponsorDetails");
            JsonNode immigrationFile = dataNode.path("ImmigrationFile");
            JsonNode activeVisas = dataNode.path("ActiveVisa");
            return switch (responseType) {


                case EMIRATES_ID -> {
                    DigitalEmiratesIdDTO dto = new DigitalEmiratesIdDTO();

                    dto.setDateOfBirth(personalInfo.path("DateOfBirth").asText("null"));
                    dto.setCurrentNationality(personalInfo.path("CurrentNationality").asText("null"));
                    dto.setGenderEn(personalInfo.path("GenderEn").asText("null"));

                    dto.setFullNameEn(personalInfo.path("FullNameEn").asText("null"));
                    dto.setFirstNameEn(personalInfo.path("FirstNameEn").asText("null"));
                    dto.setSecondNameEn(personalInfo.path("SecondNameEn").asText("null"));
                    dto.setFamilyNameEn(personalInfo.path("FamilyNameEn").asText("null"));

                    dto.setOccupationAr(personalInfo.path("OccupationAr").asText("null"));
                    dto.setOccupationEn(personalInfo.path("OccupationEn").asText("null"));

                    dto.setEmiratesIdNumber(residence.path("EmiratesIdNumber").asText("null"));
                    dto.setIssueDate(residence.path("IssueDate").asText("null"));
                    dto.setExpiryDate(residence.path("ExpiryDate").asText("null"));

                    dto.setSponsorNameAr(residence.path("SponsorNameAr").asText("null"));
                    dto.setSponsorNameEn(residence.path("SponsorNameEn").asText("null"));

                    dto.setDocumentNo(residence.path("DocumentNo").asText("null"));

                    dto.setPersonFace(documents.path("PersonFace").asText("null"));
                    dto.setIssuePlace(immigrationFile.path("IssuePlace").asText("null"));
                    dto.setDigitalSignature(documents.path("DigitalSignature").asText("null"));
                    dto.setDigitalEID(documents.path("DigitalEID").asText("null"));



                    yield dto;
                }


                case PASSPORT -> {
                    DigitalPassportDTO dto = new DigitalPassportDTO();

                    dto.setDocumentType(passport.path("DocumentType").asText("null"));
                    dto.setDocumentNo(passport.path("DocumentNo").asText("null"));

                    dto.setDocumentNationalityAbbr(
                            passport.path("DocumentNationalityAbbr").asText("null"));
                    dto.setDocumentNationality(
                            passport.path("DocumentNationality").asText("null"));

                    dto.setPassportIssueDate(passport.path("IssueDate").asText("null"));
                    dto.setPassportExpiryDate(passport.path("ExpiryDate").asText("null"));

                    dto.setFirstNameEn(personalInfo.path("FirstNameEn").asText("null"));
                    dto.setSecondNameEn(personalInfo.path("SecondNameEn").asText("null"));

                    dto.setDateOfBirth(personalInfo.path("DateOfBirth").asText("null"));
                    dto.setGenderEn(personalInfo.path("GenderEn").asText("null"));

                    dto.setPlaceOfBirthEn(personalInfo.path("PlaceOfBirthEn").asText("null"));
                    dto.setPassportIssuePlace(
                            passport.path("DocumentIssueCountry").asText("null"));

                    dto.setPersonFace(documents.path("PersonFace").asText("null"));
                    dto.setDigitalSignature(documents.path("DigitalSignature").asText("null"));
                    dto.setPassportIssuePlace(activeVisas.path("PassportIssuePlace").asText("null"));
                    yield dto;
                }

                /* ---------------- UAEID AUTH ---------------- */
                case UAEID_AUTH -> {
                    UAEIDAuthenticationDTO dto = new UAEIDAuthenticationDTO();

                    dto.setFullNameEn(personalInfo.path("FullNameEn").asText("null"));
                    dto.setDateOfBirth(personalInfo.path("DateOfBirth").asText("null"));
                    dto.setCurrentNationality(personalInfo.path("CurrentNationality").asText("null"));
                    dto.setGenderEn(personalInfo.path("GenderEn").asText("null"));
                    dto.setOccupationEn(personalInfo.path("OccupationEn").asText("null"));

                    dto.setEmiratesIdNumber(residence.path("EmiratesIdNumber").asText("null"));
                    dto.setIssueDate(residence.path("IssueDate").asText("null"));
                    dto.setExpiryDate(residence.path("ExpiryDate").asText("null"));

                    dto.setDocumentType(passport.path("DocumentType").asText("null"));
                    dto.setDocumentNo(passport.path("DocumentNo").asText("null"));
                    dto.setDocumentNationalityAbbr(
                            passport.path("DocumentNationalityAbbr").asText("null"));
                    dto.setDocumentNationality(
                            passport.path("DocumentNationality").asText("null"));

                    dto.setPassportType(passport.path("DocumentType").asText("null"));

                    dto.setPassportIssueDate(passport.path("IssueDate").asText("null"));
                    dto.setPassportExpiryDate(passport.path("ExpiryDate").asText("null"));

                    dto.setSuid(profile.getSubscriberUid());
                    dto.setLoa(profile.getLevelOfAssurance());


                    yield dto;
                }
            };

        } catch (Exception e) {
            e.printStackTrace();
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        }
    }


    @Override
    public ApiResponse getUserProfileDetailsBySuid(String suid) {
        try{

            if(suid ==null || suid.isEmpty()){
                return exceptionHandlerUtil.createErrorResponse("api.error.suid.cant.be.null");

            }

            Subscriber subscriber = subscriberRepoIface.findBySubscriberUid(suid);
            if(subscriber == null){
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.not.found");
            }
           Optional<SubscriberOnboardingData> subscriberOnboardingData = subscriberOnboardingDataRepoIface.findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(subscriber.getSubscriberUid());

            if(!subscriberOnboardingData.isPresent()){
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.ob.data.cannot.be.found");
            }

            UserProfileResponseDTO userProfileResponseDTO = new UserProfileResponseDTO();

            String json = subscriberOnboardingData.get().getOnboardingDataFieldsJson();

            JsonNode rootNode = objectMapper.readTree(json);


            JsonNode root = objectMapper.readTree(subscriberOnboardingData.get().getNiraResponse());

            JsonNode dataNode = root
                    .path("customerDetails")
                    .path("Result")
                    .path("Data");

            JsonNode personalInfo = dataNode.path("PersonalInfo");
            JsonNode passport = dataNode.path("ActivePassport");
            JsonNode residence = dataNode.path("ResidenceInfo");
            JsonNode documents = dataNode.path("Documents");
            JsonNode sponsor = dataNode.path("SponsorDetails");
            JsonNode immigrationFile = dataNode.path("ImmigrationFile");
            JsonNode activeVisas = dataNode.path("ActiveVisa");

            userProfileResponseDTO.setSuid(suid);
            userProfileResponseDTO.setBirthdate(rootNode.path("dateOfBirth").asText("null"));
            userProfileResponseDTO.setName(subscriber.getFullName());
            userProfileResponseDTO.setPhone(subscriber.getMobileNumber());
            userProfileResponseDTO.setEmail(subscriber.getEmailId());
            userProfileResponseDTO.setGender(rootNode.path("gender").asText("null"));
            userProfileResponseDTO.setId_document_type(subscriberOnboardingData.get().getIdDocType());
            userProfileResponseDTO.setId_document_number(subscriberOnboardingData.get().getIdDocNumber());
            userProfileResponseDTO.setLoa(subscriberOnboardingData.get().getLevelOfAssurance());
            userProfileResponseDTO.setCountry(rootNode.path("nationality").asText("null"));



            userProfileResponseDTO.setFullNameEn(personalInfo.path("FullNameEn").asText("null"));
            userProfileResponseDTO.setDateOfBirth(personalInfo.path("DateOfBirth").asText("null"));
            userProfileResponseDTO.setCurrentNationality(personalInfo.path("CurrentNationality").asText("null"));
            userProfileResponseDTO.setGenderEn(personalInfo.path("GenderEn").asText("null"));
            userProfileResponseDTO.setOccupationEn(personalInfo.path("OccupationEn").asText("null"));

            userProfileResponseDTO.setEmiratesIdNumber(residence.path("EmiratesIdNumber").asText("null"));
            userProfileResponseDTO.setIssueDate(residence.path("IssueDate").asText("null"));
            userProfileResponseDTO.setExpiryDate(residence.path("ExpiryDate").asText("null"));

            userProfileResponseDTO.setPassportType(passport.path("DocumentType").asText("null"));
            userProfileResponseDTO.setPassportNo(passport.path("DocumentNo").asText("null"));
            userProfileResponseDTO.setDocumentNationalityAbbr(
                    passport.path("DocumentNationalityAbbr").asText("null"));
            userProfileResponseDTO.setDocumentNationality(
                    passport.path("DocumentNationality").asText("null"));

            userProfileResponseDTO.setPassportIssueDate(passport.path("IssueDate").asText("null"));
            userProfileResponseDTO.setPassportExpiryDate(passport.path("ExpiryDate").asText("null"));

            return exceptionHandlerUtil.createSuccessResponse("api.response.fetched",userProfileResponseDTO);

        }catch (Exception e){

            e.printStackTrace();
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        }
    }




    public static String hmacSha256Base64(String data) {
        try {
            String secretKey = "DiGiTaLtRuStTeChNoLoGy";

            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec =
                    new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256");

            mac.init(keySpec);

            byte[] hmacBytes = mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hmacBytes);

        } catch (Exception e) {
            throw new RuntimeException("Error while generating HMAC SHA256", e);
        }
    }


    public static boolean verifyHmac(String data, String receivedHash) {

        String computedHash = hmacSha256Base64(data);

        logger.info("=== VERIFY HMAC DEBUG ===");
        logger.info("COMPUTED HASH = [" + computedHash + "]");
        logger.info("RECEIVED HASH = [" + receivedHash + "]");
        logger.info("EQUAL STRING  = " + computedHash.equals(receivedHash));
        logger.info("========================");

        return MessageDigest.isEqual(
                computedHash.getBytes(StandardCharsets.UTF_8),
                receivedHash.getBytes(StandardCharsets.UTF_8)
        );
    }


    @Override
    public ApiResponse getUAEIDAuthenticatinProfileBySuid(String suid) {
        try{
            if(suid==null || suid.isEmpty()){

            }

            Subscriber subscriber = subscriberRepoIface.findBySubscriberUid(suid);
            if(subscriber == null){
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.not.found");
            }
            Optional<SubscriberOnboardingData> subscriberOnboardingData = subscriberOnboardingDataRepoIface.findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(subscriber.getSubscriberUid());

            if(!subscriberOnboardingData.isPresent()){
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.ob.data.cannot.be.found");
            }

            UAEIDAuthenticationProfileDTO uaeidAuthenticationProfileDTO = new UAEIDAuthenticationProfileDTO();
            String json = subscriberOnboardingData.get().getOnboardingDataFieldsJson();

            JsonNode rootNode = objectMapper.readTree(json);


            JsonNode root = objectMapper.readTree(subscriberOnboardingData.get().getNiraResponse());

            JsonNode dataNode = root
                    .path("customerDetails")
                    .path("Result")
                    .path("Data");

            JsonNode personalInfo = dataNode.path("PersonalInfo");
            JsonNode passport = dataNode.path("ActivePassport");
            JsonNode residence = dataNode.path("ResidenceInfo");

            uaeidAuthenticationProfileDTO.setFullName(personalInfo.path("FullNameEn").asText("null"));
            uaeidAuthenticationProfileDTO.setNationality(rootNode.path("nationality").asText("null"));
            uaeidAuthenticationProfileDTO.setEmiratesIdNumber(residence.path("EmiratesIdNumber").asText("null"));
            uaeidAuthenticationProfileDTO.setEmiratesIdExpiryDate(residence.path("ExpiryDate").asText("null"));
            uaeidAuthenticationProfileDTO.setPassportExpiryDate(passport.path("ExpiryDate").asText("null"));
            uaeidAuthenticationProfileDTO.setPassportNumber(passport.path("DocumentNo").asText("null"));

            uaeidAuthenticationProfileDTO.setLoa(subscriberOnboardingData.get().getLevelOfAssurance());
            uaeidAuthenticationProfileDTO.setSuid(suid);

            return exceptionHandlerUtil.createSuccessResponse("api.response.UAEID.authentication.profile.fetched.Successfully",uaeidAuthenticationProfileDTO);





        }catch (Exception e){
            e.printStackTrace();
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        }
    }



    @Override
    public ApiResponse getVisaCredentialsByPassportNo(String passportNumber) {
        logger.info("START getVisaCredentialsByPassportNo: {}", passportNumber);

        try {
            // Validate Input
            if (passportNumber == null || passportNumber.isBlank()) {
                logger.warn(" Passport NULL/BLANK");
                return exceptionHandlerUtil.createErrorResponse( "api.error.passportNo.cant.be.null");
            }
            logger.debug(" Passport OK");

            // Fetch Subscriber
            Subscriber subscriber = subscriberRepoIface.findByPassportNumber(passportNumber);
            logger.info(" Subscriber: {}", subscriber != null ? subscriber.getSubscriberUid() : "NULL");
            if (subscriber == null) {
                logger.warn("Subscriber NOT FOUND");
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.not.found");
            }
            logger.debug("Subscriber found");

            // Fetch Latest Onboarding Data
            Optional<SubscriberOnboardingData> subscriberOnboardingData =
                    subscriberOnboardingDataRepoIface
                            .findTopBySubscriberUidOrderBySubscriberOnboardingDataIdDesc(
                                    subscriber.getSubscriberUid());

            logger.info("Onboarding data: {}", subscriberOnboardingData.isPresent());
            if (subscriberOnboardingData.isEmpty()) {
                logger.warn(" No onboarding data");
                return exceptionHandlerUtil.createErrorResponse("api.error.subscriber.ob.data.cannot.be.found");
            }
            logger.debug("Onboarding data found");

            // Parse NIRA Response JSON
            String niraResponse = subscriberOnboardingData.get().getNiraResponse();
            logger.info("NIRA length: {}", niraResponse != null ? niraResponse.length() : 0);

            logger.debug(" Parsing JSON...");
            JsonNode root = objectMapper.readTree(niraResponse);
            logger.debug(" JSON parsed");

            JsonNode dataNode = root.path("customerDetails").path("Result").path("Data");
            logger.info("DataNode exists: {}", !dataNode.isMissingNode());

            if (dataNode.isMissingNode() || dataNode.isEmpty()) {
                logger.error(" DataNode missing/empty");
                return exceptionHandlerUtil.createErrorResponse( "api.error.invalid.niraresponse.structure");
            }
            logger.debug("DataNode OK");

            // Create and populate flat DTO directly
            logger.debug(" Creating VisaResponseDTO...");
            VisaResponseDTO visaResponseDTO = new VisaResponseDTO();
            String uidNumber = subscriber.getSubscriberUid();
            visaResponseDTO.setUidNumber(uidNumber);
            logger.debug("UID set: {}", uidNumber);

            // ImmigrationFile.FileNumber
            visaResponseDTO.setFileNumber(dataNode.path("ImmigrationFile").path("FileNumber").asText("null"));
            logger.debug("FileNumber OK");

            // ActivePassport
            visaResponseDTO.setDocumentNo(dataNode.path("ActivePassport").path("DocumentNo").asText("null"));
            visaResponseDTO.setDocumentType(dataNode.path("ActivePassport").path("DocumentType").asText("null"));
            logger.debug("ActivePassport OK");

            // PersonalInfo
            visaResponseDTO.setFullNameEn(dataNode.path("PersonalInfo").path("FullNameEn").asText("null"));
            visaResponseDTO.setFullNameAr(dataNode.path("PersonalInfo").path("FullNameAr").asText("null"));
            visaResponseDTO.setPlaceOfBirthEn(dataNode.path("PersonalInfo").path("PlaceOfBirthEn").asText("null"));
            visaResponseDTO.setPlaceOfBirthAr(dataNode.path("PersonalInfo").path("PlaceOfBirthAr").asText("null"));
            visaResponseDTO.setOccupationEn(dataNode.path("PersonalInfo").path("OccupationEn").asText("null"));
            visaResponseDTO.setOccupationAr(dataNode.path("PersonalInfo").path("OccupationAr").asText("null"));
            visaResponseDTO.setCurrentNationality(dataNode.path("PersonalInfo").path("CurrentNationality").asText("null"));
            logger.debug("PersonalInfo OK");

            // ActiveVisa
            visaResponseDTO.setVisaType(dataNode.path("ActiveVisa").path("VisaType").asText("null"));
            visaResponseDTO.setIssueDate(dataNode.path("ActiveVisa").path("IssueDate").asText("null"));
            visaResponseDTO.setExpiryDate(dataNode.path("ActiveVisa").path("ExpiryDate").asText("null"));
            logger.debug("ActiveVisa OK");

            // Documents.PersonFace
            visaResponseDTO.setPersonFace(dataNode.path("Documents").path("PersonFace").asText("null"));
            logger.debug("Documents OK");

            logger.info("SUCCESS for passport: {}", passportNumber);

            return exceptionHandlerUtil.createSuccessResponse( "api.response.fetched",visaResponseDTO);

        } catch (JsonProcessingException e) {
            logger.error("JSON PARSE FAILED for {}: {}", passportNumber, e.getMessage(), e);
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        } catch (Exception e) {
            logger.error("CRASH at passport {}: {}", passportNumber, e.getMessage(), e);
            e.printStackTrace();
            return exceptionHandlerUtil.createErrorResponse("api.error.something.went.wrong");
        }
    }



    private LocalDate parseDateSafely(String date) {
        if (date == null || date.isBlank() || "1970-01-01".equals(date)) {
            return null;
        }
        try {
            return LocalDate.parse(date); // Handles yyyy-MM-dd for @JsonFormat
        } catch (Exception e) {
            return null;
        }
    }

}
