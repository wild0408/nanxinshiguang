package com.wild0408.nanxinshiguang.feature.electricity.data

import com.wild0408.nanxinshiguang.core.network.HttpClientFactory

fun createElectricityApi(): ElectricityApi = ElectricityApi(
    HttpClientFactory.createDirectClient(
        installJson = true,
    ),
)
