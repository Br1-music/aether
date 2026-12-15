package com.example.data.repository

import com.example.data.local.dao.ProfileDao
import com.example.data.local.entity.ProfileEntity
import com.example.domain.model.Profile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepository(private val profileDao: ProfileDao) {

    val allProfiles: Flow<List<Profile>> = profileDao.observeAllProfiles().map { list ->
        list.map { it.toDomain() }
    }

    val activeProfile: Flow<Profile?> = profileDao.observeActiveProfile().map { it?.toDomain() }

    suspend fun getActiveProfile(): Profile? = profileDao.getActiveProfile()?.toDomain()

    suspend fun getProfileById(id: Long): Profile? = profileDao.getProfileById(id)?.toDomain()

    suspend fun saveProfile(profile: Profile, makeActive: Boolean = true): Long {
        val entity = ProfileEntity.fromDomain(profile)
        val savedId = if (profile.id == 0L) {
            profileDao.insertProfile(entity)
        } else {
            profileDao.updateProfile(entity)
            profile.id
        }
        if (makeActive) {
            profileDao.setActiveProfile(savedId)
        }
        return savedId
    }

    suspend fun setActiveProfile(profileId: Long) {
        profileDao.setActiveProfile(profileId)
    }

    suspend fun deleteProfile(profileId: Long) {
        profileDao.deleteProfileById(profileId)
        val currentActive = profileDao.getActiveProfile()
        if (currentActive == null) {
            // Leave empty or let UI choose another profile
        }
    }
}
