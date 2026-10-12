package com.dietitian.dto;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ClientWorkspaceRequest {

    private String driveFolderUrl;

    private String clinicalNotes;
}
